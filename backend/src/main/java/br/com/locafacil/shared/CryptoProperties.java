package br.com.locafacil.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * @param cpfKey chave AES-256 em Base64 (32 bytes) para criptografar CPFs. Vem da variável
 * CPF_ENCRYPTION_KEY; sem ela o backend não sobe. Perder a chave é perder os CPFs gravados.
 */
@Validated
@ConfigurationProperties(prefix = "app.crypto")
public record CryptoProperties(@NotBlank(message = "defina CPF_ENCRYPTION_KEY") String cpfKey) {
}
