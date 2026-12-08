package br.com.locafacil.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TenantFlowTest {

	private static final String CARLOS = """
			{"name": "Carlos Pereira", "cpf": "529.982.247-25", "email": "Carlos@Exemplo.com",
			 "phone": "(11) 98765-4321"}
			""";

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void createsTenantAndNeverReturnsTheFullCpf() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		MvcTestResult result = create(ana, CARLOS);

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(contentOf(result)).doesNotContain("52998224725").doesNotContain("529.982.247-25");
		assertThat(result).bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.cpfMasked").isEqualTo("***.982.247-**");
			assertThat(json).extractingPath("$.email").isEqualTo("carlos@exemplo.com");
			assertThat(json).extractingPath("$.phone").isEqualTo("+5511987654321");
		});
	}

	@Test
	void storesCpfEncryptedInTheDatabase() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long id = idOf(create(ana, CARLOS));

		String stored = jdbc.queryForObject("select cpf_encrypted from tenants where id = ?", String.class, id);

		assertThat(stored).startsWith("v1:").doesNotContain("52998224725");
	}

	@Test
	void onlyNameIsRequired() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		MvcTestResult result = create(ana, """
				{"name": "Dona Maria"}
				""");

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.cpfMasked").isNull();
	}

	@Test
	void rejectsInvalidCpfAndPhone() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		MvcTestResult badCpf = create(ana, """
				{"name": "Carlos", "cpf": "111.111.111-11"}
				""");
		MvcTestResult badPhone = create(ana, """
				{"name": "Carlos", "phone": "1234"}
				""");
		MvcTestResult badEmail = create(ana, """
				{"name": "", "email": "nao-e-email"}
				""");

		assertThat(badCpf).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CPF");
		assertThat(badPhone).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("INVALID_PHONE");
		assertThat(badEmail).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors")
			.asMap()
			.containsOnlyKeys("name", "email");
	}

	@Test
	void updateWithBlankCpfKeepsTheStoredOne() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long id = idOf(create(ana, CARLOS));

		MvcTestResult updated = update(ana, id, """
				{"name": "Carlos P.", "cpf": "", "email": "", "phone": ""}
				""");

		assertThat(updated).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.name").isEqualTo("Carlos P.");
			assertThat(json).extractingPath("$.cpfMasked").isEqualTo("***.982.247-**");
			assertThat(json).extractingPath("$.email").isNull();
			assertThat(json).extractingPath("$.phone").isNull();
		});
	}

	@Test
	void listsSortedByNameAndArchives() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long zeca = idOf(create(ana, "{\"name\": \"Zeca\"}"));
		long bia = idOf(create(ana, "{\"name\": \"Bia\"}"));

		assertThat(ids(list(ana, false))).containsExactly(bia, zeca);

		assertThat(post(ana, "/api/v1/tenants/{id}/archive", zeca)).hasStatusOk();
		assertThat(ids(list(ana, false))).containsExactly(bia);
		assertThat(ids(list(ana, true))).containsExactly(zeca);

		assertThat(post(ana, "/api/v1/tenants/{id}/unarchive", zeca)).hasStatusOk();
		assertThat(ids(list(ana, false))).containsExactly(bia, zeca);
	}

	@Test
	void ownersNeverSeeOrChangeEachOthersTenants() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");
		long anaTenant = idOf(create(ana, CARLOS));

		assertThat(ids(list(bruno, false))).isEmpty();
		assertThat(mvc.get().uri("/api/v1/tenants/{id}", anaTenant).session(bruno)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(update(bruno, anaTenant, "{\"name\": \"Invasor\"}")).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(post(bruno, "/api/v1/tenants/{id}/archive", anaTenant)).hasStatus(HttpStatus.NOT_FOUND);

		assertThat(mvc.get().uri("/api/v1/tenants/{id}", anaTenant).session(ana)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.name")
			.isEqualTo("Carlos Pereira");
	}

	@Test
	void requiresAuthentication() {
		assertThat(mvc.get().uri("/api/v1/tenants")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private MvcTestResult create(MockHttpSession session, String json) {
		return mvc.post()
			.uri("/api/v1/tenants")
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private MvcTestResult update(MockHttpSession session, long id, String json) {
		return mvc.put()
			.uri("/api/v1/tenants/{id}", id)
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private MvcTestResult list(MockHttpSession session, boolean archived) {
		return mvc.get().uri("/api/v1/tenants?archived={a}", archived).session(session).exchange();
	}

	private MvcTestResult post(MockHttpSession session, String uri, long id) {
		return mvc.post().uri(uri, id).session(session).with(RealCsrf.token(mvc)).exchange();
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CREATED);
		return ((Number) JsonPath.read(contentOf(result), "$.id")).longValue();
	}

	private static List<Long> ids(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		List<Map<String, Object>> items = JsonPath.read(contentOf(result), "$");
		return items.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
	}

	private static String contentOf(MvcTestResult result) {
		try {
			return result.getMvcResult().getResponse().getContentAsString();
		}
		catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

}
