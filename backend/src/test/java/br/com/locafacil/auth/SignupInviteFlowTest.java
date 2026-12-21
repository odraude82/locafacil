package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;
import br.com.locafacil.auth.IpLimits.Action;

@Tag("spec-013")
@SpringBootTest(properties = "app.client-ip-header=Fly-Client-IP")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SignupInviteFlowTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	private String ip = "198.51.100.1";

	@Test
	@DisplayName("CA-013.1: com o código certo, a conta é criada")
	void acceptsTheRightCode() {
		assertThat(signup(uniqueEmail(), "\"convite-teste\"")).hasStatus(HttpStatus.CREATED);
		assertThat(signup(uniqueEmail(), "\" convite-teste \"")).hasStatus(HttpStatus.CREATED);
	}

	@Test
	@DisplayName("CA-013.2: código errado ou ausente responde 403 e nada é gravado")
	void rejectsWrongOrMissingCode() {
		for (String code : new String[] { "\"outro\"", "\"\"", "null" }) {
			String email = uniqueEmail();
			assertThat(signup(email, code)).hasStatus(HttpStatus.FORBIDDEN)
				.bodyJson()
				.extractingPath("$.code")
				.isEqualTo("INVALID_INVITE");
			assertThat(jdbc.queryForObject("select count(*) from owners where email = ?", Long.class, email)).isZero();
		}
	}

	@Test
	@DisplayName("CA-013.4: sem convite, e-mail já cadastrado e e-mail novo recebem a mesma resposta")
	void doesNotRevealAccounts() throws Exception {
		String email = uniqueEmail();
		assertThat(signup(email, "\"convite-teste\"")).hasStatus(HttpStatus.CREATED);

		MvcTestResult known = signup(email, "\"outro\"");
		MvcTestResult unknown = signup(uniqueEmail(), "\"outro\"");

		assertThat(known).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(unknown).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(known.getResponse().getContentAsString()).isEqualTo(unknown.getResponse().getContentAsString());
	}

	@Test
	@DisplayName("CA-013.5: muitas tentativas erradas do mesmo IP respondem 429, até com o código certo")
	void limitsWrongCodes() {
		ip = "198.51.100.2";
		for (int i = 0; i < Action.INVALID_INVITE.max; i++) {
			assertThat(signup(uniqueEmail(), "\"outro\"")).hasStatus(HttpStatus.FORBIDDEN);
		}
		assertThat(signup(uniqueEmail(), "\"convite-teste\"")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);

		ip = "198.51.100.3";
		assertThat(signup(uniqueEmail(), "\"convite-teste\"")).hasStatus(HttpStatus.CREATED);
	}

	private MvcTestResult signup(String email, String jsonCode) {
		return post("signup", """
				{"name": "Ana", "email": "%s", "password": "senha-segura-123", "inviteCode": %s}
				""".formatted(email, jsonCode));
	}

	private MvcTestResult post(String action, String json) {
		return mvc.post()
			.uri("/api/v1/auth/" + action)
			.with(RealCsrf.token(mvc))
			.header("Fly-Client-IP", ip)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private static String uniqueEmail() {
		return "locador-" + UUID.randomUUID() + "@exemplo.com";
	}

}
