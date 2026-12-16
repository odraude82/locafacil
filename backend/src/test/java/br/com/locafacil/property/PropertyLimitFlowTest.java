package br.com.locafacil.property;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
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

/** Os demais testes usam um limite maior (src/test/resources); aqui vale o do lançamento. */
@Tag("spec-011")
@SpringBootTest(properties = "PROPERTY_LIMIT=1")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PropertyLimitFlowTest {

	private static final String HOUSE = """
			{"type": "HOUSE", "street": "Av. Brasil", "number": "10", "city": "Recife", "state": "PE"}
			""";

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@DisplayName("CA-011.1: o segundo imóvel ativo é recusado e nada é gravado")
	void rejectsSecondProperty() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		assertThat(create(ana)).hasStatus(HttpStatus.CREATED);

		MvcTestResult second = create(ana);

		assertLimitReached(second);
		assertThat(second).bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("Por enquanto, cada conta pode ter 1 imóvel ativo. Para usar outro, arquive o atual.");
		assertThat(count(ana, false)).isEqualTo(1);
		assertThat(count(ana, true)).isZero();
	}

	@Test
	@DisplayName("CA-011.2: arquivar libera a vaga; reativar no limite é recusado")
	void archivingFreesTheSlot() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long first = idOf(create(ana));
		assertThat(post(ana, first, "archive")).hasStatusOk();
		assertThat(create(ana)).hasStatus(HttpStatus.CREATED);

		assertLimitReached(post(ana, first, "unarchive"));

		assertThat(count(ana, false)).isEqualTo(1);
		assertThat(count(ana, true)).isEqualTo(1);
	}

	@Test
	@DisplayName("CA-011.3: no limite, editar e reativar o que já está ativo funcionam")
	void editingIsNeverBlocked() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = idOf(create(ana));

		assertThat(update(ana, property)).hasStatusOk();
		assertThat(post(ana, property, "unarchive")).hasStatusOk();
	}

	@Test
	@DisplayName("CA-011.4: quem já passou do limite mantém os imóveis, mas não cadastra outro")
	void ownersAboveTheLimitKeepTheirProperties() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long first = idOf(create(ana));
		assertThat(post(ana, first, "archive")).hasStatusOk();
		long second = idOf(create(ana));
		jdbc.update("update properties set active = true where id = ?", first);

		assertThat(count(ana, false)).isEqualTo(2);
		assertThat(update(ana, first)).hasStatusOk();
		assertThat(update(ana, second)).hasStatusOk();
		assertLimitReached(create(ana));
	}

	@Test
	@DisplayName("CA-011.5: cadastros simultâneos não furam o limite")
	void simultaneousRequestsRespectTheLimit() throws Exception {
		// Várias rodadas: uma só poderia passar por sorte, sem o bloqueio.
		for (int round = 0; round < 10; round++) {
			MockHttpSession ana = TestOwners.signup(mvc, "Ana");
			var start = new CountDownLatch(1);
			Callable<Integer> attempt = () -> {
				start.await();
				return create(ana).getResponse().getStatus();
			};
			try (var pool = Executors.newFixedThreadPool(2)) {
				var a = pool.submit(attempt);
				var b = pool.submit(attempt);
				start.countDown();
				assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder(201, 409);
			}
			assertThat(count(ana, false)).isEqualTo(1);
		}
	}

	@Test
	@DisplayName("CA-011.6: o limite é por locador, e imóvel alheio responde 404")
	void limitIsPerOwner() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");
		long anaProperty = idOf(create(ana));
		assertThat(post(ana, anaProperty, "archive")).hasStatusOk();

		assertThat(create(bruno)).hasStatus(HttpStatus.CREATED);
		assertThat(post(bruno, anaProperty, "unarchive")).hasStatus(HttpStatus.NOT_FOUND);
	}

	private static void assertLimitReached(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("PROPERTY_LIMIT_REACHED");
	}

	private MvcTestResult create(MockHttpSession session) {
		return mvc.post()
			.uri("/api/v1/properties")
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(HOUSE)
			.exchange();
	}

	private MvcTestResult update(MockHttpSession session, long id) {
		return mvc.put()
			.uri("/api/v1/properties/{id}", id)
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(HOUSE)
			.exchange();
	}

	private MvcTestResult post(MockHttpSession session, long id, String action) {
		return mvc.post()
			.uri("/api/v1/properties/{id}/{action}", id, action)
			.session(session)
			.with(RealCsrf.token(mvc))
			.exchange();
	}

	private int count(MockHttpSession session, boolean archived) {
		var result = mvc.get().uri("/api/v1/properties?archived={a}", archived).session(session).exchange();
		assertThat(result).hasStatusOk();
		return JsonPath.<List<Object>>read(contentOf(result), "$").size();
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CREATED);
		return JsonPath.<Number>read(contentOf(result), "$.id").longValue();
	}

	private static String contentOf(MvcTestResult result) {
		try {
			return result.getResponse().getContentAsString();
		}
		catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

}
