package br.com.locafacil.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import br.com.locafacil.TestcontainersConfiguration;

/** O backend serve o build do Angular; aqui um index.html e um .js de teste (src/test/resources/static). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SpaWebConfigTest {

	@Autowired
	MockMvcTester mvc;

	@Test
	void rootForwardsToIndexWithoutLogin() {
		// O Spring Boot encaminha "/" para o index.html (o MockMvc não segue o encaminhamento).
		assertThat(mvc.get().uri("/")).hasStatusOk().hasForwardedUrl("index.html");
	}

	@Test
	void servesStaticFiles() {
		assertThat(mvc.get().uri("/main-TEST.js")).hasStatusOk().bodyText().contains("console.log");
	}

	@Test
	void angularRoutesFallBackToIndex() {
		assertThat(mvc.get().uri("/imoveis/3/editar")).hasStatusOk().bodyText().contains("<app-root>");
	}

	@Test
	void missingFileWithExtensionIsNotFound() {
		assertThat(mvc.get().uri("/nao-existe.js")).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void apiIsStillProtectedAndNeverFallsBackToIndex() {
		assertThat(mvc.get().uri("/api/v1/properties")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void nonGetOutsideApiIsDenied() {
		assertThat(mvc.post().uri("/imoveis")).hasStatus(HttpStatus.FORBIDDEN);
	}

}
