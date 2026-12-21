package br.com.locafacil.owner;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-011")
@SpringBootTest(properties = "PROPERTY_LIMIT=2")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PropertyLimitProfileTest {

	@Autowired
	MockMvcTester mvc;

	@Test
	@DisplayName("CA-011.7: com limite 2, aceita dois imóveis, recusa o terceiro e informa o limite")
	void usesTheConfiguredLimit() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");

		assertThat(createProperty(ana)).hasStatus(HttpStatus.CREATED);
		assertThat(createProperty(ana)).hasStatus(HttpStatus.CREATED);
		assertThat(createProperty(ana)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("Por enquanto, cada conta pode ter 2 imóveis ativos. Para usar outro, arquive um deles.");
		assertThat(mvc.get().uri("/api/v1/auth/me").session(ana)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.propertyLimit")
			.isEqualTo(2);
	}

	@Test
	@DisplayName("CA-011.7: cadastro, login e perfil também informam o limite")
	void everyOwnerResponseHasTheLimit() {
		String account = """
				{"name": "Ana", "email": "limite@exemplo.com", "password": "senha-segura-123", "inviteCode": "convite-teste"}
				""";
		MvcTestResult signup = mvc.post()
			.uri("/api/v1/auth/signup")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(account)
			.exchange();
		assertThat(signup).hasStatus(HttpStatus.CREATED).bodyJson().extractingPath("$.propertyLimit").isEqualTo(2);

		MvcTestResult login = mvc.post()
			.uri("/api/v1/auth/login")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(account)
			.exchange();
		assertThat(login).hasStatusOk().bodyJson().extractingPath("$.propertyLimit").isEqualTo(2);

		MvcTestResult update = mvc.put()
			.uri("/api/v1/owners/me")
			.session((MockHttpSession) login.getRequest().getSession(false))
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\": \"Ana Souza\"}")
			.exchange();
		assertThat(update).hasStatusOk().bodyJson().extractingPath("$.propertyLimit").isEqualTo(2);
	}

	@Test
	@DisplayName("CA-011.7: sem a variável, o limite é 1")
	void defaultsToOne() throws IOException {
		var environment = new MockEnvironment();
		new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))
			.forEach(environment.getPropertySources()::addLast);

		assertThat(environment.getProperty("app.limits.active-properties")).isEqualTo("1");
	}

	private MvcTestResult createProperty(MockHttpSession session) {
		return mvc.post()
			.uri("/api/v1/properties")
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"type": "HOUSE", "street": "Av. Brasil", "number": "10", "city": "Recife", "state": "PE"}
					""")
			.exchange();
	}

}
