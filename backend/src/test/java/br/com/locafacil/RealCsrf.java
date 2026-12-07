package br.com.locafacil;

import static org.assertj.core.api.Assertions.assertThat;

import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import jakarta.servlet.http.Cookie;

/**
 * Token CSRF obtido como o navegador obtém: cookie XSRF-TOKEN de uma requisição GET, devolvido no
 * cabeçalho X-XSRF-TOKEN.
 * <p>
 * Não use {@code SecurityMockMvcRequestPostProcessors.csrf()}: ele troca o repositório de tokens do
 * filtro de CSRF, que é compartilhado pelo contexto de teste em cache, e a aplicação para de enviar o
 * cookie nos testes seguintes.
 */
public final class RealCsrf {

	private RealCsrf() {
	}

	public static RequestPostProcessor token(MockMvcTester mvc) {
		Cookie cookie = mvc.get().uri("/api/v1/auth/me").exchange().getMvcResult().getResponse().getCookie("XSRF-TOKEN");
		assertThat(cookie).as("cookie XSRF-TOKEN enviado pelo backend").isNotNull();
		return request -> {
			request.setCookies(cookie);
			request.addHeader("X-XSRF-TOKEN", cookie.getValue());
			return request;
		};
	}

}
