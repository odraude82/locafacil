package br.com.locafacil.shared;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TimeConfig {

	static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

	@Bean
	Clock clock() {
		return Clock.system(BUSINESS_ZONE);
	}

}
