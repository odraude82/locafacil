package br.com.locafacil;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Substitui o envio por SMTP nos testes que verificam e-mails. */
@TestConfiguration(proxyBeanMethods = false)
public class FakeMailConfiguration {

	@Bean
	@Primary
	FakeMailSender fakeMailSender() {
		return new FakeMailSender();
	}

}
