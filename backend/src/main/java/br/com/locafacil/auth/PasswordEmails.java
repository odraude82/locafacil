package br.com.locafacil.auth;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import br.com.locafacil.notification.Email;
import br.com.locafacil.notification.EmailKind;
import br.com.locafacil.notification.EmailProperties;
import br.com.locafacil.owner.Owner;

/** Textos dos e-mails de senha (spec 010). */
@Component
class PasswordEmails {

	private static final Pattern PLAIN_NAME = Pattern.compile("[\\p{L}\\p{M}'’-]{1,40}");

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	private final String baseUrl;

	PasswordEmails(EmailProperties properties) {
		this.baseUrl = properties.baseUrl().replaceAll("/+$", "");
	}

	Email resetLink(Owner owner, String token) {
		String greeting = greeting(owner.getName());
		// Depois do "#": o navegador não envia o token ao servidor (R-010.3).
		String link = baseUrl + "/redefinir-senha#token=" + token;
		String text = """
				%s

				Recebemos um pedido para criar uma nova senha no zéAluguel. Abra o link abaixo:

				%s

				O link vale por 1 hora e só pode ser usado uma vez.

				Se não foi você, ignore este e-mail: sua senha continua a mesma.
				""".formatted(greeting, link);
		String html = """
				<p>%s</p>
				<p>Recebemos um pedido para criar uma nova senha no zéAluguel.</p>
				<p><a href="%s">Criar nova senha</a></p>
				<p>O link vale por 1 hora e só pode ser usado uma vez.</p>
				<p>Se não foi você, ignore este e-mail: sua senha continua a mesma.</p>
				""".formatted(greeting, link);
		return new Email(EmailKind.PASSWORD_RESET, owner.getId(), owner.getEmail(), "Crie uma nova senha no zéAluguel",
				text, html);
	}

	Email passwordChanged(Owner owner, ZonedDateTime when) {
		String greeting = greeting(owner.getName());
		String link = baseUrl + "/esqueci-senha";
		String date = when.format(DATE);
		String time = when.format(TIME);
		String text = """
				%s

				A senha da sua conta no zéAluguel foi alterada em %s, às %s (horário de Brasília).

				Se não foi você, crie uma nova senha agora:

				%s
				""".formatted(greeting, date, time, link);
		String html = """
				<p>%s</p>
				<p>A senha da sua conta no zéAluguel foi alterada em %s, às %s (horário de Brasília).</p>
				<p>Se não foi você, <a href="%s">crie uma nova senha agora</a>.</p>
				""".formatted(greeting, date, time, link);
		return new Email(EmailKind.PASSWORD_CHANGED, owner.getId(), owner.getEmail(), "Sua senha foi alterada", text,
				html);
	}

	/**
	 * Só o primeiro nome, e só se parecer um nome: qualquer um pode criar conta com o e-mail de outra
	 * pessoa e pôr um link ou HTML no campo nome, que sairia num e-mail nosso.
	 */
	private static String greeting(String name) {
		String first = name.strip().split("\\s+", 2)[0];
		return PLAIN_NAME.matcher(first).matches() ? "Olá, " + first + "!" : "Olá!";
	}

}
