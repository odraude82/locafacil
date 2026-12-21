package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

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
import br.com.locafacil.MutableClock;
import br.com.locafacil.MutableClockConfiguration;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;
import br.com.locafacil.auth.IpLimits.Action;

@Tag("spec-010")
@SpringBootTest(properties = "app.client-ip-header=Fly-Client-IP")
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class, FakeMailConfiguration.class })
class IpLimitsFlowTest {

	private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

	@Autowired
	MockMvcTester mvc;

	@Autowired
	MutableClock clock;

	/** IP da requisição: cada teste usa os seus. */
	private String ip = newIp();

	@Test
	@DisplayName("CA-010.12: login com senha errada, limite por IP mesmo trocando de e-mail")
	void limitsLoginFailures() {
		assertLimited(Action.LOGIN_FAILURE, HttpStatus.UNAUTHORIZED, () -> post("/api/v1/auth/login", """
				{"email": "%s", "password": "senha-errada-123"}
				""".formatted(uniqueEmail())));
	}

	@Test
	@DisplayName("CA-010.12: contas criadas, limite por IP")
	void limitsSignups() {
		assertLimited(Action.SIGNUP, HttpStatus.CREATED, () -> post("/api/v1/auth/signup", """
				{"name": "Ana", "email": "%s", "password": "senha-segura-123", "inviteCode": "convite-teste"}
				""".formatted(uniqueEmail())));
	}

	@Test
	@DisplayName("CA-010.12: pedidos de link, limite por IP")
	void limitsResetRequests() {
		assertLimited(Action.RESET_REQUEST, HttpStatus.ACCEPTED,
				() -> post("/api/v1/auth/forgot-password", "{\"email\": \"%s\"}".formatted(uniqueEmail())));
	}

	@Test
	@DisplayName("CA-010.12: redefinição com link inválido, limite por IP")
	void limitsInvalidTokens() {
		assertLimited(Action.INVALID_RESET_TOKEN, HttpStatus.BAD_REQUEST, () -> post("/api/v1/auth/reset-password", """
				{"token": "%s", "newPassword": "senha-nova-456"}
				""".formatted(ResetToken.generate())));
	}

	/** Também cobre o CA-010.13: os IPs diferentes vêm do cabeçalho; a conexão é sempre a mesma. */
	private void assertLimited(Action action, HttpStatus allowed, Supplier<MvcTestResult> request) {
		for (int i = 0; i < action.max; i++) {
			assertThat(request.get()).hasStatus(allowed);
		}
		assertThat(request.get()).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("TOO_MANY_REQUESTS");

		String blockedIp = ip;
		ip = newIp();
		assertThat(request.get()).hasStatus(allowed);

		ip = blockedIp;
		clock.advance(action.window);
		assertThat(request.get()).hasStatus(allowed);
	}

	private MvcTestResult post(String uri, String json) {
		return mvc.post()
			.uri(uri)
			.with(RealCsrf.token(mvc))
			.header("Fly-Client-IP", ip)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private static String newIp() {
		return "203.0.113." + NEXT_IP.getAndIncrement();
	}

	private static String uniqueEmail() {
		return "locador-" + UUID.randomUUID() + "@exemplo.com";
	}

}
