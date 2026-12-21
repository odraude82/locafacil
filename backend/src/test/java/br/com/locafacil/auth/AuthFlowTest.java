package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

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

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthFlowTest {

	private static final String PASSWORD = "senha-segura-123";

	@Autowired
	MockMvcTester mvc;

	@Test
	void signupStartsSessionAndReturnsProfile() {
		String email = uniqueEmail();

		MvcTestResult result = signup("Ana Souza", email);

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.email").isEqualTo(email);
		assertThat(result).bodyJson().doesNotHavePath("$.passwordHash");
		assertThat(mvc.get().uri("/api/v1/auth/me").session(sessionOf(result))).hasStatusOk()
			.bodyJson()
			.extractingPath("$.name")
			.isEqualTo("Ana Souza");
	}

	@Test
	void meWithoutSessionIsUnauthorized() {
		assertThat(mvc.get().uri("/api/v1/auth/me")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void signupNormalizesEmailAndRejectsDuplicates() {
		String email = uniqueEmail();
		assertThat(signup("Ana", email.toUpperCase())).hasStatus(HttpStatus.CREATED);

		MvcTestResult duplicate = signup("Outra Ana", email);

		assertThat(duplicate).hasStatus(HttpStatus.CONFLICT);
		assertThat(duplicate).bodyJson().extractingPath("$.code").isEqualTo("EMAIL_ALREADY_USED");
	}

	@Test
	void signupWithInvalidFieldsReturnsFieldErrors() {
		MvcTestResult result = mvc.post()
			.uri("/api/v1/auth/signup")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"name": "", "email": "nao-e-email", "password": "curta", "inviteCode": "convite-teste"}
					""")
			.exchange();

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.errors.email").isEqualTo("E-mail inválido.");
		assertThat(result).bodyJson().extractingPath("$.errors.password").isNotNull();
		assertThat(result).bodyJson().extractingPath("$.errors.name").isNotNull();
	}

	@Test
	void loginWithCorrectPasswordStartsSession() {
		String email = uniqueEmail();
		signup("Ana", email);

		MvcTestResult result = login(email, PASSWORD);

		assertThat(result).hasStatusOk();
		assertThat(mvc.get().uri("/api/v1/auth/me").session(sessionOf(result))).hasStatusOk();
	}

	@Test
	void loginFailuresUseTheSameGenericMessage() {
		String email = uniqueEmail();
		signup("Ana", email);

		MvcTestResult wrongPassword = login(email, "senha-errada-123");
		MvcTestResult unknownEmail = login(uniqueEmail(), PASSWORD);

		for (MvcTestResult result : new MvcTestResult[] { wrongPassword, unknownEmail }) {
			assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
			assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("E-mail ou senha inválidos.");
		}
	}

	@Test
	void loginIsBlockedAfterTooManyFailures() {
		String email = uniqueEmail();
		signup("Ana", email);
		for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
			assertThat(login(email, "senha-errada-123")).hasStatus(HttpStatus.UNAUTHORIZED);
		}

		assertThat(login(email, PASSWORD)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
	}

	@Test
	void stateChangingRequestWithoutCsrfTokenIsForbidden() {
		assertThat(mvc.post()
			.uri("/api/v1/auth/login")
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"email": "%s", "password": "%s"}
					""".formatted(uniqueEmail(), PASSWORD))).hasStatus(HttpStatus.FORBIDDEN);
	}

	@Test
	void csrfTokenFromCookieIsAcceptedInHeaderLikeAngularDoes() {
		MvcTestResult first = mvc.get().uri("/api/v1/auth/me").exchange();
		Cookie xsrf = first.getMvcResult().getResponse().getCookie("XSRF-TOKEN");
		assertThat(xsrf).as("cookie XSRF-TOKEN enviado ao navegador").isNotNull();
		assertThat(xsrf.isHttpOnly()).isFalse();

		MvcTestResult signup = mvc.post()
			.uri("/api/v1/auth/signup")
			.cookie(xsrf)
			.header("X-XSRF-TOKEN", xsrf.getValue())
			.contentType(MediaType.APPLICATION_JSON)
			.content(signupJson("Ana", uniqueEmail()))
			.exchange();

		assertThat(signup).hasStatus(HttpStatus.CREATED);
	}

	@Test
	void logoutEndsSession() {
		MockHttpSession session = sessionOf(signup("Ana", uniqueEmail()));

		assertThat(mvc.post().uri("/api/v1/auth/logout").session(session).with(RealCsrf.token(mvc)))
			.hasStatus(HttpStatus.NO_CONTENT);

		assertThat(mvc.get().uri("/api/v1/auth/me").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void ownerUpdatesOwnProfileAndPixKeyIsNormalized() {
		MockHttpSession session = sessionOf(signup("Ana", uniqueEmail()));

		MvcTestResult result = updateMe(session, """
				{"name": "Ana Souza", "pixKeyType": "PHONE", "pixKey": "(11) 98765-4321"}
				""");

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.pixKey").isEqualTo("+5511987654321");
		assertThat(result).bodyJson().extractingPath("$.name").isEqualTo("Ana Souza");
	}

	@Test
	void invalidPixKeyIsRejected() {
		MockHttpSession session = sessionOf(signup("Ana", uniqueEmail()));

		MvcTestResult result = updateMe(session, """
				{"name": "Ana", "pixKeyType": "CPF", "pixKey": "111.111.111-11"}
				""");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_PIX_KEY");
	}

	@Test
	void eachOwnerOnlySeesAndChangesOwnProfile() {
		String anaEmail = uniqueEmail();
		String bruno = uniqueEmail();
		MockHttpSession anaSession = sessionOf(signup("Ana", anaEmail));
		MockHttpSession brunoSession = sessionOf(signup("Bruno", bruno));

		updateMe(brunoSession, """
				{"name": "Bruno Lima", "pixKeyType": "EMAIL", "pixKey": "bruno@ex.com"}
				""");

		assertThat(mvc.get().uri("/api/v1/auth/me").session(anaSession)).bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.email").isEqualTo(anaEmail);
				assertThat(json).extractingPath("$.name").isEqualTo("Ana");
				assertThat(json).extractingPath("$.pixKey").isNull();
			});
	}

	@Test
	void updatingProfileRequiresAuthentication() {
		assertThat(mvc.put()
			.uri("/api/v1/owners/me")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\": \"Ana\"}")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private MvcTestResult signup(String name, String email) {
		return mvc.post()
			.uri("/api/v1/auth/signup")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(signupJson(name, email))
			.exchange();
	}

	private MvcTestResult login(String email, String password) {
		return mvc.post()
			.uri("/api/v1/auth/login")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"email": "%s", "password": "%s"}
					""".formatted(email, password))
			.exchange();
	}

	private MvcTestResult updateMe(MockHttpSession session, String json) {
		return mvc.put()
			.uri("/api/v1/owners/me")
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private static String signupJson(String name, String email) {
		return """
				{"name": "%s", "email": "%s", "password": "%s", "inviteCode": "convite-teste"}
				""".formatted(name, email, PASSWORD);
	}

	private static MockHttpSession sessionOf(MvcTestResult result) {
		var session = (MockHttpSession) result.getMvcResult().getRequest().getSession(false);
		assertThat(session).as("sessão criada").isNotNull();
		return session;
	}

	private static String uniqueEmail() {
		return "locador-" + UUID.randomUUID() + "@exemplo.com";
	}

}
