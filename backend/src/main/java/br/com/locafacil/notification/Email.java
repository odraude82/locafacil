package br.com.locafacil.notification;

/**
 * E-mail a enviar. Publicado como evento ({@code ApplicationEventPublisher}); o {@link EmailSender}
 * envia depois que a transação é confirmada.
 */
public record Email(EmailKind kind, long ownerId, String to, String subject, String text, String html) {

	/** Sem endereço nem conteúdo (pode ter token), para não vazar em logs. */
	@Override
	public String toString() {
		return "Email[kind=" + kind + ", ownerId=" + ownerId + "]";
	}

}
