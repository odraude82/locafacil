package br.com.locafacil.owner;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

/**
 * @param activeProperties imóveis ativos que cada locador pode ter (variável PROPERTY_LIMIT; spec 011)
 */
@Validated
@ConfigurationProperties(prefix = "app.limits")
public record OwnerLimits(@Min(value = 1, message = "PROPERTY_LIMIT deve ser 1 ou mais") int activeProperties) {
}
