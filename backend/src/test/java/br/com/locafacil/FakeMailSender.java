package br.com.locafacil;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.jspecify.annotations.Nullable;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import jakarta.mail.internet.MimeMessage;

/** Guarda as mensagens em vez de enviar; pode simular falha do servidor SMTP. */
public class FakeMailSender extends JavaMailSenderImpl {

	private final List<MimeMessage> sent = new CopyOnWriteArrayList<>();

	private volatile @Nullable MailException failure;

	@Override
	protected void doSend(MimeMessage[] messages, Object @Nullable [] originalMessages) {
		MailException toThrow = failure;
		if (toThrow != null) {
			throw toThrow;
		}
		sent.addAll(List.of(messages));
	}

	public List<MimeMessage> sent() {
		return sent;
	}

	public void failWith(MailException failure) {
		this.failure = failure;
	}

	public void reset() {
		sent.clear();
		failure = null;
	}

}
