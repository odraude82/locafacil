package br.com.locafacil.notification;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/** Envia os e-mails em segundo plano, depois que a transação é confirmada (R-010.14). */
@Component
@EnableConfigurationProperties(EmailProperties.class)
class EmailSender {

	private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

	private final JavaMailSender mail;

	private final EmailProperties properties;

	EmailSender(JavaMailSender mail, EmailProperties properties) {
		this.mail = mail;
		this.properties = properties;
	}

	@Async
	@TransactionalEventListener
	void send(Email email) {
		try {
			mail.send(toMessage(email));
		}
		catch (Exception e) {
			// Só as classes das exceções: a mensagem do SMTP costuma trazer o endereço do destinatário.
			log.error("Falha ao enviar e-mail {} do locador {}: {} ({})", email.kind(), email.ownerId(),
					e.getClass().getName(), NestedExceptionUtils.getMostSpecificCause(e).getClass().getName());
		}
	}

	private MimeMessage toMessage(Email email) throws MessagingException, UnsupportedEncodingException {
		MimeMessage message = mail.createMimeMessage();
		var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
		var from = new InternetAddress(properties.from());
		// Recodifica o nome: o "é" de zéAluguel não pode ir direto no cabeçalho.
		from.setPersonal(from.getPersonal(), StandardCharsets.UTF_8.name());
		helper.setFrom(from);
		helper.setTo(email.to());
		helper.setSubject(email.subject());
		helper.setText(email.text(), email.html());
		return message;
	}

}
