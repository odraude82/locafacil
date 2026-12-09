package br.com.locafacil.shared;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Jobs com @Scheduled (uma instância só; ver AGENTS.md). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class SchedulingConfig {

}
