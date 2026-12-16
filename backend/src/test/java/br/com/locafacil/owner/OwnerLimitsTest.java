package br.com.locafacil.owner;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

@Tag("spec-011")
class OwnerLimitsTest {

	private final ApplicationContextRunner context = new ApplicationContextRunner()
		.withUserConfiguration(Config.class);

	@Test
	@DisplayName("CA-011.8: limite menor que 1 impede o backend de subir")
	void rejectsLimitBelowOne() {
		context.withPropertyValues("app.limits.active-properties=0")
			.run(c -> assertThat(c).getFailure().rootCause().hasMessageContaining("PROPERTY_LIMIT"));
		context.withPropertyValues("app.limits.active-properties=1").run(c -> assertThat(c).hasNotFailed());
	}

	@Configuration
	@EnableConfigurationProperties(OwnerLimits.class)
	static class Config {

	}

}
