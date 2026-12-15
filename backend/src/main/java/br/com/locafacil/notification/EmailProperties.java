package br.com.locafacil.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * @param from remetente, no formato {@code Nome <endereco>} (variável MAIL_FROM)
 * @param baseUrl endereço do site usado nos links dos e-mails (variável APP_BASE_URL)
 */
@Validated
@ConfigurationProperties(prefix = "app.mail")
public record EmailProperties(@NotBlank(message = "defina MAIL_FROM") String from,
		@NotBlank(message = "defina APP_BASE_URL") String baseUrl) {
}
