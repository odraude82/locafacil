package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.FakeMailConfiguration;
import br.com.locafacil.FakeMailSender;
import br.com.locafacil.MutableClock;
import br.com.locafacil.MutableClockConfiguration;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;

@Tag("spec-010")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class, FakeMailConfiguration.class })
class PasswordResetFlowTest {

	private static final String PASSWORD = "senha-segura-123";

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
				{"name": "%s", "email": "%s", "password": "%s"}
				""".formatted(name, email, PASSWORD))).hasStatus(HttpStatus.CREATED);
		return email;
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
