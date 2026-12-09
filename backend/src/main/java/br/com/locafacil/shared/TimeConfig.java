package br.com.locafacil.shared;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TimeConfig {

	static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

	@Bean
	Clock clock() {
		return Clock.system(BUSINESS_ZONE);
	}

	/** {@code @PastOrPresent} e afins usam o mesmo "hoje" da aplicação (e o relógio dos testes). */
	@Bean
	ValidationConfigurationCustomizer validationClock(Clock clock) {
		return configuration -> configuration.clockProvider(() -> clock);
	}

}
