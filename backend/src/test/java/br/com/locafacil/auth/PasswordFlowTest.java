package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.mail.MailSendException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.FakeMailConfiguration;
import br.com.locafacil.FakeMailSender;
import br.com.locafacil.MutableClock;
import br.com.locafacil.MutableClockConfiguration;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;

@Tag("spec-010")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class, FakeMailConfiguration.class })
class PasswordFlowTest {

	private static final String PASSWORD = "senha-segura-123";

	private static final String NEW_PASSWORD = "senha-nova-456";

	private static final Pattern LINK = Pattern
		.compile("http://localhost:4200/redefinir-senha#token=([A-Za-z0-9_-]{43})");

	@Autowired
	MockMvcTester mvc;

	@Autowired
	MutableClock clock;

	@Autowired
	FakeMailSender mail;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void setUp() {
		mail.reset();
	}

	@Test
	@DisplayName("CA-010.1: pedir o link responde 202 e envia o link com APP_BASE_URL, mesmo com outro Host")
	void sendsLink() throws Exception {
		String email = signup("Ana Souza");

		MvcTestResult result = mvc.post()
			.uri("http://site-falso.com/api/v1/auth/forgot-password")
			.with(RealCsrf.token(mvc))
			.header("Host", "site-falso.com")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\": \"%s\"}".formatted(email.toUpperCase()))
			.exchange();

		assertThat(result).hasStatus(HttpStatus.ACCEPTED).body().isEmpty();
		MimeMessage message = awaitEmails(email, 1).getFirst();
		assertThat(message.getSubject()).isEqualTo("Crie uma nova senha no zéAluguel");
		assertThat(contentOf(message)).contains("Olá, Ana!", "1 hora").containsPattern(LINK).doesNotContain("site-falso");
	}

	@Test
	@DisplayName("CA-010.1: nome que não parece nome não vai para o e-mail")
	void suspiciousNameIsNotUsed() throws Exception {
		String email = signup("http://golpe.example/premio <b>Clique</b>");

		forgot(email);

		assertThat(contentOf(awaitEmails(email, 1).getFirst())).contains("Olá!").doesNotContain("golpe", "Clique");
	}

	@Test
	@DisplayName("CA-010.2: e-mail sem conta recebe resposta idêntica e nenhum e-mail sai")
	void unknownEmailGetsSameResponse() throws Exception {
		String email = signup("Ana");

		MvcTestResult known = forgot(email);
		MvcTestResult unknown = forgot(uniqueEmail());

		assertThat(unknown).hasStatus(known.getResponse().getStatus());
		assertThat(unknown.getResponse().getContentAsString()).isEqualTo(known.getResponse().getContentAsString());
		assertThat(unknown.getResponse().getHeaderNames()).isEqualTo(known.getResponse().getHeaderNames());
		awaitEmails(email, 1);
		await().during(Duration.ofMillis(300)).until(() -> mail.sent().size() == 1);
	}

	@Test
	@DisplayName("CA-010.6: o banco guarda o hash do token, e não o token")
	void storesOnlyHash() throws Exception {
		String email = signup("Ana");

		forgot(email);

		String token = tokenIn(awaitEmails(email, 1).getFirst());
		assertThat(storedHash(email)).isEqualTo(ResetToken.hash(token)).isNotEqualTo(token).hasSize(64);
	}

	@Test
	@DisplayName("CA-010.11: o quarto pedido na mesma hora responde 202, não envia e mantém o terceiro link")
	void limitsRequestsPerEmail() throws Exception {
		String email = signup("Ana");
		for (int i = 1; i <= 3; i++) {
			forgot(email);
			awaitEmails(email, i);
		}
		String thirdToken = tokenIn(awaitEmails(email, 3).getLast());

		assertThat(forgot(email)).hasStatus(HttpStatus.ACCEPTED);

		await().during(Duration.ofMillis(300)).until(() -> emailsTo(email).size() == 3);
		assertThat(storedHash(email)).isEqualTo(ResetToken.hash(thirdToken));

		clock.advance(Duration.ofHours(1));
		forgot(email);
		awaitEmails(email, 4);
	}

	@Test
	@DisplayName("CA-010.3: com o link válido, a senha nova entra e a antiga não")
	void resetsPassword() throws Exception {
		String email = signup("Ana");
		String token = requestToken(email);

		MvcTestResult result = reset(token, NEW_PASSWORD);

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(result.getMvcResult().getRequest().getSession(false)).as("não faz login").isNull();
		assertThat(login(email, NEW_PASSWORD)).hasStatusOk();
		assertThat(login(email, PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("CA-010.4: link já usado é recusado")
	void rejectsUsedToken() throws Exception {
		String email = signup("Ana");
		String token = requestToken(email);
		assertThat(reset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

		assertInvalidToken(reset(token, "outra-senha-789"));

		assertThat(login(email, NEW_PASSWORD)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.4: link vale até 1 hora; depois é recusado")
	void rejectsExpiredToken() throws Exception {
		String email = signup("Ana");
		String token = requestToken(email);
		clock.advance(Duration.ofHours(1));

		assertInvalidToken(reset(token, NEW_PASSWORD));

		assertThat(login(email, PASSWORD)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.4: link substituído por outro é recusado, e o novo vale")
	void rejectsReplacedToken() throws Exception {
		String email = signup("Ana");
		String first = requestToken(email);
		forgot(email);
		String second = tokenIn(awaitEmails(email, 2).getLast());

		assertInvalidToken(reset(first, NEW_PASSWORD));

		assertThat(login(email, PASSWORD)).hasStatusOk();
		assertThat(reset(second, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	@DisplayName("CA-010.4: link inexistente, vazio ou ausente é recusado")
	void rejectsUnknownToken() {
		assertInvalidToken(reset(ResetToken.generate(), NEW_PASSWORD));
		assertInvalidToken(reset("", NEW_PASSWORD));
		assertInvalidToken(post("/api/v1/auth/reset-password", "{\"newPassword\": \"%s\"}".formatted(NEW_PASSWORD)));
	}

	@Test
	@DisplayName("CA-010.5: senha nova curta ou longa demais responde 400 e não gasta o link")
	void invalidPasswordKeepsToken() throws Exception {
		String email = signup("Ana");
		String token = requestToken(email);

		for (String invalid : List.of("1234567", "a".repeat(65))) {
			assertThat(reset(token, invalid)).hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson()
				.extractingPath("$.errors.newPassword")
				.isEqualTo("A senha deve ter entre 8 e 64 caracteres.");
		}

		assertThat(reset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	@DisplayName("CA-010.7: redefinir encerra todas as sessões da conta, e só as dela")
	void resetEndsAllSessions() throws Exception {
		String email = signup("Ana");
		MockHttpSession first = sessionOf(login(email, PASSWORD));
		MockHttpSession second = sessionOf(login(email, PASSWORD));
		MockHttpSession other = TestOwners.signup(mvc, "Bia");
		String token = requestToken(email);
		assertThat(me(first)).hasStatusOk();

		reset(token, NEW_PASSWORD);

		assertThat(me(first)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(me(second)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(me(other)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.10: depois de redefinir, sai o aviso de senha alterada")
	void notifiesPasswordChange() throws Exception {
		clock.setToday(LocalDate.of(2026, 12, 15));
		String email = signup("Ana Souza");

		reset(requestToken(email), NEW_PASSWORD);

		MimeMessage notice = awaitEmails(email, 2).getLast();
		assertThat(notice.getSubject()).isEqualTo("Sua senha foi alterada");
		assertThat(contentOf(notice)).contains("Olá, Ana!", "15/12/2026, às 10:00", "http://localhost:4200/esqueci-senha");
	}

	@Test
	@DisplayName("CA-010.10: se o aviso falhar ao redefinir, a senha nova continua valendo")
	void noticeFailureKeepsNewPassword() throws Exception {
		String email = signup("Ana");
		String token = requestToken(email);
		mail.failWith(new MailSendException("fora do ar"));

		assertThat(reset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

		assertThat(login(email, NEW_PASSWORD)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.8: trocar logado mantém a sessão atual, encerra as outras e invalida o link pendente")
	void changeKeepsOnlyCurrentSession() throws Exception {
		String email = signup("Ana");
		MockHttpSession current = sessionOf(login(email, PASSWORD));
		MockHttpSession other = sessionOf(login(email, PASSWORD));
		String pendingToken = requestToken(email);

		assertThat(change(current, PASSWORD, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

		assertThat(me(current)).hasStatusOk();
		assertThat(me(other)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertInvalidToken(reset(pendingToken, "outra-senha-789"));
		assertThat(login(email, NEW_PASSWORD)).hasStatusOk();
		assertThat(login(email, PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("CA-010.9: senha atual errada responde 400 e nada muda; depois de 5 erros, 429")
	void changeRequiresCurrentPassword() {
		String email = signup("Ana");
		MockHttpSession session = sessionOf(login(email, PASSWORD));

		for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
			assertThat(change(session, "senha-errada-123", NEW_PASSWORD)).hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson()
				.extractingPath("$.code")
				.isEqualTo("WRONG_PASSWORD");
		}

		assertThat(change(session, PASSWORD, NEW_PASSWORD)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		clock.advance(LoginAttemptLimiter.WINDOW);
		assertThat(login(email, NEW_PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(login(email, PASSWORD)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.9: trocar a senha sem sessão responde 401")
	void changeRequiresSession() {
		assertThat(change(new MockHttpSession(), PASSWORD, NEW_PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("CA-010.10: depois de trocar logado, sai o aviso; se ele falhar, a senha nova continua valendo")
	void changeNotifies() throws Exception {
		String email = signup("Ana");
		MockHttpSession session = sessionOf(login(email, PASSWORD));

		change(session, PASSWORD, NEW_PASSWORD);

		assertThat(awaitEmails(email, 1).getFirst().getSubject()).isEqualTo("Sua senha foi alterada");

		mail.failWith(new MailSendException("fora do ar"));
		assertThat(change(session, NEW_PASSWORD, "outra-senha-789")).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(login(email, "outra-senha-789")).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.14: redefinir libera na hora o login bloqueado por senhas erradas")
	void resetUnblocksLogin() throws Exception {
		String email = signup("Ana");
		for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
			login(email, "senha-errada-123");
		}
		assertThat(login(email, PASSWORD)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);

		reset(requestToken(email), NEW_PASSWORD);

		assertThat(login(email, NEW_PASSWORD)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-010.5: senha acima de 72 bytes (muitos acentos) responde 400 na redefinição e no cadastro")
	void rejectsPasswordTooLongForBcrypt() throws Exception {
		String tooLong = "é".repeat(37);
		String message = "Senha longa demais. Use menos letras acentuadas ou símbolos.";
		String token = requestToken(signup("Ana"));

		assertThat(reset(token, tooLong)).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors.newPassword")
			.isEqualTo(message);
		assertThat(post("/api/v1/auth/signup", """
				{"name": "Ana", "email": "%s", "password": "%s", "inviteCode": "convite-teste"}
				""".formatted(uniqueEmail(), tooLong))).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors.password")
			.isEqualTo(message);

		assertThat(reset(token, "é".repeat(36))).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	@DisplayName("Pedido com e-mail inválido responde 400 com a mensagem do campo")
	void rejectsInvalidEmail() {
		assertThat(forgot("nao-e-email")).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors.email")
			.isEqualTo("E-mail inválido.");
	}

	private String signup(String name) {
		String email = uniqueEmail();
		assertThat(post("/api/v1/auth/signup", """
				{"name": "%s", "email": "%s", "password": "%s", "inviteCode": "convite-teste"}
				""".formatted(name, email, PASSWORD))).hasStatus(HttpStatus.CREATED);
		return email;
	}

	/** Pede o primeiro link da conta e devolve o token que chegou por e-mail. */
	private String requestToken(String email) throws Exception {
		forgot(email);
		return tokenIn(awaitEmails(email, 1).getFirst());
	}

	private MvcTestResult reset(String token, String newPassword) {
		return post("/api/v1/auth/reset-password", """
				{"token": "%s", "newPassword": "%s"}
				""".formatted(token, newPassword));
	}

	private MvcTestResult login(String email, String password) {
		return post("/api/v1/auth/login", """
				{"email": "%s", "password": "%s"}
				""".formatted(email, password));
	}

	private MvcTestResult change(MockHttpSession session, String currentPassword, String newPassword) {
		return mvc.put()
			.uri("/api/v1/owners/me/password")
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"currentPassword": "%s", "newPassword": "%s"}
					""".formatted(currentPassword, newPassword))
			.exchange();
	}

	private MvcTestResult me(MockHttpSession session) {
		return mvc.get().uri("/api/v1/auth/me").session(session).exchange();
	}

	private static MockHttpSession sessionOf(MvcTestResult result) {
		return (MockHttpSession) result.getMvcResult().getRequest().getSession(false);
	}

	private static void assertInvalidToken(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("INVALID_RESET_TOKEN");
	}

	private MvcTestResult forgot(String email) {
		return post("/api/v1/auth/forgot-password", "{\"email\": \"%s\"}".formatted(email));
	}

	private MvcTestResult post(String uri, String json) {
		return mvc.post()
			.uri(uri)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private String storedHash(String email) {
		return jdbc.queryForObject("""
				select t.token_hash from password_reset_tokens t join owners o on o.id = t.owner_id where o.email = ?
				""", String.class, email);
	}

	private List<MimeMessage> awaitEmails(String to, int count) {
		return await().until(() -> emailsTo(to), found -> found.size() == count);
	}

	private List<MimeMessage> emailsTo(String to) {
		return mail.sent().stream().filter(message -> {
			try {
				return message.getAllRecipients()[0].toString().equals(to);
			}
			catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}).toList();
	}

	private static String tokenIn(MimeMessage message) throws Exception {
		Matcher matcher = LINK.matcher(contentOf(message));
		assertThat(matcher.find()).as("link no e-mail").isTrue();
		return matcher.group(1);
	}

	/** Texto simples e HTML juntos. */
	private static String contentOf(Part part) throws Exception {
		if (part.getContent() instanceof Multipart parts) {
			var content = new StringBuilder();
			for (int i = 0; i < parts.getCount(); i++) {
				BodyPart child = parts.getBodyPart(i);
				content.append(contentOf(child)).append('\n');
			}
			return content.toString();
		}
		return part.getContent().toString();
	}

	private static String uniqueEmail() {
		return "locador-" + UUID.randomUUID() + "@exemplo.com";
	}

}
