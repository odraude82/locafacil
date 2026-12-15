package br.com.locafacil.notification;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Métodos {@code @Async} (envio de e-mail) no executor padrão do Spring Boot. */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class AsyncConfig {

}
