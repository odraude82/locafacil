package br.com.locafacil.owner;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import br.com.locafacil.MutableClock;
import br.com.locafacil.MutableClockConfiguration;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-012")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class })
class TermsAcceptanceTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Test
	@DisplayName("CA-012.1: o cadastro grava a versão vigente dos termos e o momento do aceite")
	void signupRecordsAcceptance() {
		clock.setToday(LocalDate.of(2027, 1, 20));
		assertThat(post("signup", "aceite@exemplo.com")).hasStatus(HttpStatus.CREATED);

		var row = jdbc.queryForMap("select terms_version, terms_accepted_at from owners where email = ?",
				"aceite@exemplo.com");
		assertThat(row.get("terms_version")).isEqualTo(Terms.CURRENT_VERSION);
		assertThat(((Timestamp) row.get("terms_accepted_at")).toInstant()).isEqualTo(clock.instant());
	}

	@Test
	@DisplayName("CA-012.2: conta anterior, sem aceite gravado, entra e vê o perfil")
	void accountsWithoutAcceptanceKeepWorking() {
		assertThat(post("signup", "antiga@exemplo.com")).hasStatus(HttpStatus.CREATED);
		jdbc.update("update owners set terms_version = null, terms_accepted_at = null where email = ?",
				"antiga@exemplo.com");

		MvcTestResult login = post("login", "antiga@exemplo.com");

		assertThat(login).hasStatusOk();
		var session = (MockHttpSession) login.getRequest().getSession(false);
		assertThat(mvc.get().uri("/api/v1/auth/me").session(session)).hasStatusOk();
	}

	private MvcTestResult post(String action, String email) {
		return mvc.post()
			.uri("/api/v1/auth/" + action)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"name": "Ana", "email": "%s", "password": "senha-segura-123", "inviteCode": "convite-teste"}
					""".formatted(email))
			.exchange();
	}

}
