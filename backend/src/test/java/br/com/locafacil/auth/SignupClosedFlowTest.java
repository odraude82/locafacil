package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.FakeMailConfiguration;
import br.com.locafacil.FakeMailSender;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;
import br.com.locafacil.owner.OwnerDtos.SignupRequest;
import br.com.locafacil.owner.OwnerService;

@Tag("spec-013")
@SpringBootTest(properties = "SIGNUP_CODE=")
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, FakeMailConfiguration.class })
class SignupClosedFlowTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	OwnerService owners;

	@Autowired
	FakeMailSender mail;

	@Test
	@DisplayName("CA-013.3: sem SIGNUP_CODE, ninguém cria conta, nem com código vazio")
	void nobodySignsUp() {
		for (String code : new String[] { "\"convite-teste\"", "\"\"", "\"  \"", "null" }) {
			assertThat(post("signup", """
					{"name": "Ana", "email": "%s", "password": "senha-segura-123", "inviteCode": %s}
					""".formatted(uniqueEmail(), code))).hasStatus(HttpStatus.FORBIDDEN);
		}
	}

	@Test
	@DisplayName("CA-013.6: com o cadastro fechado, quem já tem conta entra e recupera a senha")
	void existingAccountsKeepWorking() {
		String email = uniqueEmail();
		owners.signup(new SignupRequest("Ana", email, "senha-segura-123", null));

		assertThat(post("login", """
				{"email": "%s", "password": "senha-segura-123"}
				""".formatted(email))).hasStatusOk();
		assertThat(post("forgot-password", "{\"email\": \"%s\"}".formatted(email))).hasStatus(HttpStatus.ACCEPTED);
		await().untilAsserted(() -> assertThat(mail.sent()).hasSize(1));
	}

	private MvcTestResult post(String action, String json) {
		return mvc.post()
			.uri("/api/v1/auth/" + action)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private static String uniqueEmail() {
		return "locador-" + UUID.randomUUID() + "@exemplo.com";
	}

}
