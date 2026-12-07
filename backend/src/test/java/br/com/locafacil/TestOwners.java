package br.com.locafacil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Cria locadores pela API e devolve a sessão já autenticada, para testes de integração.
 */
public final class TestOwners {

	private TestOwners() {
	}

	public static MockHttpSession signup(MockMvcTester mvc, String name) {
		MvcTestResult result = mvc.post()
			.uri("/api/v1/auth/signup")
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"name": "%s", "email": "%s", "password": "senha-segura-123"}
					""".formatted(name, "locador-" + UUID.randomUUID() + "@exemplo.com"))
			.exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);
		var session = (MockHttpSession) result.getMvcResult().getRequest().getSession(false);
		assertThat(session).isNotNull();
		return session;
	}

}
