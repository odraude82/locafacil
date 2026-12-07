package br.com.locafacil.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PropertyFlowTest {

	private static final String APARTMENT = """
			{"nickname": "Apto Centro", "type": "APARTMENT", "street": "Rua das Flores", "number": "120",
			 "complement": "apto 42", "neighborhood": "Centro", "city": "Campinas", "state": "sp",
			 "zipCode": "13010-100", "iptuAmount": 85.50, "condoAmount": 420.00}
			""";

	private static final String MINIMAL_HOUSE = """
			{"type": "HOUSE", "street": "Av. Brasil", "number": "s/n", "city": "Recife", "state": "PE"}
			""";

	@Autowired
	MockMvcTester mvc;

	@Test
	void createsPropertyWithNormalizedFields() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		MvcTestResult result = create(ana, APARTMENT);

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).headers().containsHeader("Location");
		assertThat(result).bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.state").isEqualTo("SP");
			assertThat(json).extractingPath("$.zipCode").isEqualTo("13010100");
			assertThat(json).extractingPath("$.iptuAmount").isEqualTo(85.5);
			assertThat(json).extractingPath("$.active").isEqualTo(true);
		});
	}

	@Test
	void onlyAddressCityStateAndTypeAreRequired() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		MvcTestResult result = create(ana, MINIMAL_HOUSE);

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.nickname").isNull();
		assertThat(result).bodyJson().extractingPath("$.iptuAmount").isNull();
	}

	@Test
	void rejectsInvalidFieldsWithMessages() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		MvcTestResult result = create(ana, """
				{"type": "HOUSE", "street": "", "number": "1", "city": "Recife", "state": "XX",
				 "zipCode": "123", "iptuAmount": -1, "condoAmount": 10.555}
				""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("street", "state",
				"zipCode", "iptuAmount", "condoAmount");
	}

	@Test
	void listsUpdatesArchivesAndReactivates() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long apto = idOf(create(ana, APARTMENT));
		long casa = idOf(create(ana, MINIMAL_HOUSE));

		assertThat(ids(list(ana, false))).containsExactly(apto, casa);

		MvcTestResult updated = mvc.put()
			.uri("/api/v1/properties/{id}", casa)
			.session(ana)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(MINIMAL_HOUSE.replace("\"number\": \"s/n\"", "\"number\": \"77\""))
			.exchange();
		assertThat(updated).hasStatusOk().bodyJson().extractingPath("$.number").isEqualTo("77");

		assertThat(post(ana, "/api/v1/properties/{id}/archive", apto)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.active")
			.isEqualTo(false);
		assertThat(ids(list(ana, false))).containsExactly(casa);
		assertThat(ids(list(ana, true))).containsExactly(apto);

		assertThat(post(ana, "/api/v1/properties/{id}/unarchive", apto)).hasStatusOk();
		assertThat(ids(list(ana, false))).containsExactly(apto, casa);
	}

	@Test
	void ownersNeverSeeOrChangeEachOthersProperties() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");
		long anaProperty = idOf(create(ana, APARTMENT));
		create(bruno, MINIMAL_HOUSE);

		assertThat(ids(list(bruno, false))).doesNotContain(anaProperty).hasSize(1);
		assertThat(mvc.get().uri("/api/v1/properties/{id}", anaProperty).session(bruno))
			.hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.put()
			.uri("/api/v1/properties/{id}", anaProperty)
			.session(bruno)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(MINIMAL_HOUSE)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(post(bruno, "/api/v1/properties/{id}/archive", anaProperty)).hasStatus(HttpStatus.NOT_FOUND);

		assertThat(mvc.get().uri("/api/v1/properties/{id}", anaProperty).session(ana)).hasStatusOk()
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.street").isEqualTo("Rua das Flores");
				assertThat(json).extractingPath("$.active").isEqualTo(true);
			});
	}

	@Test
	void requiresAuthentication() {
		assertThat(mvc.get().uri("/api/v1/properties")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private MvcTestResult create(MockHttpSession session, String json) {
		return mvc.post()
			.uri("/api/v1/properties")
			.session(session)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private MvcTestResult list(MockHttpSession session, boolean archived) {
		return mvc.get().uri("/api/v1/properties?archived={a}", archived).session(session).exchange();
	}

	private MvcTestResult post(MockHttpSession session, String uri, long id) {
		return mvc.post().uri(uri, id).session(session).with(csrf()).exchange();
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CREATED);
		return ((Number) com.jayway.jsonpath.JsonPath.read(contentOf(result), "$.id")).longValue();
	}

	@SuppressWarnings("unchecked")
	private static List<Long> ids(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		List<Map<String, Object>> items = com.jayway.jsonpath.JsonPath.read(contentOf(result), "$");
		return items.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
	}

	private static String contentOf(MvcTestResult result) {
		try {
			return result.getMvcResult().getResponse().getContentAsString();
		}
		catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

}
