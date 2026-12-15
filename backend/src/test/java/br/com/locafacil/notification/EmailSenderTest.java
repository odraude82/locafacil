package br.com.locafacil.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.mail.MailSendException;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.locafacil.FakeMailConfiguration;
import br.com.locafacil.FakeMailSender;
import br.com.locafacil.TestcontainersConfiguration;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

@Tag("spec-010")
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
@Import({ TestcontainersConfiguration.class, FakeMailConfiguration.class })
class EmailSenderTest {

	private static final String TOKEN = "token-secreto-abc";

	private static final Email EMAIL = new Email(EmailKind.PASSWORD_RESET, 42, "ana@exemplo.com",
			"Crie uma nova senha no zéAluguel", "Olá! Link: " + TOKEN, "<p>Olá! Link: " + TOKEN + "</p>");

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	TransactionTemplate transaction;

	@Autowired
	FakeMailSender mail;

	@BeforeEach
	void setUp() {
		mail.reset();
	}

	@Test
	@DisplayName("R-010.14: o e-mail só sai depois que a transação é confirmada")
	void sendsAfterCommit() throws Exception {
		transaction.executeWithoutResult(status -> {
			events.publishEvent(EMAIL);
			await().during(Duration.ofMillis(200)).until(() -> mail.sent().isEmpty());
		});

		await().until(() -> mail.sent().size() == 1);
		MimeMessage message = mail.sent().getFirst();
		message.saveChanges();
		assertThat(message.getSubject()).isEqualTo("Crie uma nova senha no zéAluguel");
		assertThat(message.getRecipients(Message.RecipientType.TO)).containsExactly(new InternetAddress("ana@exemplo.com"));
		var from = (InternetAddress) message.getFrom()[0];
		assertThat(from.getAddress()).isEqualTo("nao-responda@zealuguel.com.br");
		assertThat(from.getPersonal()).isEqualTo("zéAluguel");
		// Cabeçalho só com ASCII: o "é" precisa ir codificado (RFC 2047).
		assertThat(message.getHeader("From", null)).isASCII();
	}

	@Test
	@DisplayName("R-010.14: transação desfeita não envia e-mail")
	void doesNotSendAfterRollback() {
		transaction.executeWithoutResult(status -> {
			events.publishEvent(EMAIL);
			status.setRollbackOnly();
		});

		await().during(Duration.ofMillis(300)).until(() -> mail.sent().isEmpty());
	}

	@Test
	@DisplayName("CA-010.15: falha no envio vai para o log sem o endereço nem o token")
	void logsFailureWithoutPersonalData(CapturedOutput output) {
		mail.failWith(new MailSendException("550 <ana@exemplo.com> recusado",
				new IllegalStateException("conteúdo com " + TOKEN)));

		transaction.executeWithoutResult(status -> events.publishEvent(EMAIL));

		await().until(() -> output.getAll().contains("Falha ao enviar e-mail"));
		assertThat(output.getAll()).contains("PASSWORD_RESET", "42", "MailSendException", "IllegalStateException")
			.doesNotContain("ana@exemplo.com", TOKEN);
	}

	@Test
	@DisplayName("CA-010.15: o texto do objeto Email não revela o endereço nem o conteúdo")
	void toStringHidesPersonalData() {
		assertThat(EMAIL.toString()).contains("PASSWORD_RESET", "42").doesNotContain("ana@exemplo.com", TOKEN);
	}

}
