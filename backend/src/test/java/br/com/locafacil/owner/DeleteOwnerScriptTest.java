package br.com.locafacil.owner;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import com.jayway.jsonpath.JsonPath;

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;

/** Roda scripts/delete-owner.sql com o psql de verdade, como em produção. */
@Tag("spec-012")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DeleteOwnerScriptTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PostgreSQLContainer postgres;

	@Test
	@DisplayName("CA-012.3: apaga tudo do locador escolhido e nada do outro")
	void deletesOnlyTheChosenOwner() throws Exception {
		long ana = ownerWithEverything("ana.exclusao@exemplo.com");
		long bruno = ownerWithEverything("bruno.exclusao@exemplo.com");
		var anaBefore = rowsOf(ana);
		var brunoBefore = rowsOf(bruno);
		assertThat(anaBefore.values()).as("todas as tabelas com dados").allMatch(n -> n > 0);

		ExecResult preview = run("-v", "email=ana.exclusao@exemplo.com");
		assertThat(preview.getExitCode()).as(preview.getStderr()).isZero();
		assertThat(rowsOf(ana)).as("sem confirmar, nada muda").isEqualTo(anaBefore);

		ExecResult confirmed = run("-v", "email=Ana.Exclusao@exemplo.com", "-v", "confirmar=sim");
		assertThat(confirmed.getExitCode()).as(confirmed.getStderr()).isZero();

		assertThat(rowsOf(ana).values()).containsOnly(0L);
		assertThat(rowsOf(bruno)).isEqualTo(brunoBefore);
		assertThat(jdbc.queryForObject(
				"select count(*) from document_contents c where not exists (select 1 from documents d where d.id = c.document_id)",
				Long.class))
			.isZero();
	}

	@Test
	@DisplayName("CA-012.3: sem e-mail ou com e-mail desconhecido, termina com erro")
	void failsWithoutAKnownOwner() throws Exception {
		assertThat(run("-v", "email=ninguem@exemplo.com", "-v", "confirmar=sim").getExitCode()).isNotZero();
		assertThat(run().getExitCode()).isNotZero();
	}

	private ExecResult run(String... variables) throws Exception {
		postgres.copyFileToContainer(MountableFile.forHostPath(Path.of("../scripts/delete-owner.sql")),
				"/tmp/delete-owner.sql");
		var command = new java.util.ArrayList<>(
				List.of("psql", "-U", postgres.getUsername(), "-d", postgres.getDatabaseName()));
		command.addAll(List.of(variables));
		command.addAll(List.of("-f", "/tmp/delete-owner.sql"));
		return postgres.execInContainer(command.toArray(String[]::new));
	}

	/** Linhas do locador em cada tabela; tabela nova com owner_id entra sozinha na conta. */
	private Map<String, Long> rowsOf(long owner) {
		var rows = new TreeMap<String, Long>();
		rows.put("owners", jdbc.queryForObject("select count(*) from owners where id = ?", Long.class, owner));
		for (String table : jdbc.queryForList("""
				select table_name from information_schema.columns
				where table_schema = 'public' and column_name = 'owner_id'""", String.class)) {
			rows.put(table,
					jdbc.queryForObject("select count(*) from " + table + " where owner_id = ?", Long.class, owner));
		}
		assertThat(rows).containsKeys("properties", "tenants", "leases", "charges", "documents",
				"password_reset_tokens");
		return rows;
	}

	private long ownerWithEverything(String email) {
		MvcTestResult signup = post(null, "/api/v1/auth/signup",
				"{\"name\": \"Ana\", \"email\": \"%s\", \"password\": \"senha-segura-123\", \"inviteCode\": \"convite-teste\"}".formatted(email));
		assertThat(signup).hasStatus(HttpStatus.CREATED);
		var session = (MockHttpSession) signup.getRequest().getSession(false);
		long property = idOf(post(session, "/api/v1/properties",
				"{\"type\": \"HOUSE\", \"street\": \"Rua A\", \"number\": \"1\", \"city\": \"Recife\", \"state\": \"PE\"}"));
		long tenant = idOf(post(session, "/api/v1/tenants", "{\"name\": \"Carlos\"}"));
		long lease = idOf(post(session, "/api/v1/leases", """
				{"propertyId": %d, "tenantId": %d, "rentAmount": 1000.00, "dueDay": 5, "startDate": "%s",
				 "durationMonths": 12, "adjustmentIndex": "IPCA"}
				""".formatted(property, tenant, java.time.LocalDate.now())));
		var pdf = new MockMultipartFile("file", "contrato.pdf", "application/pdf",
				"%PDF-1.7 teste".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		assertThat(mvc.put()
			.uri("/api/v1/leases/{id}/document", lease)
			.multipart()
			.file(pdf)
			.session(session)
			.with(RealCsrf.token(mvc))).hasStatusOk();
		long owner = jdbc.queryForObject("select id from owners where email = ?", Long.class, email);
		jdbc.update("insert into password_reset_tokens values (?, ?, now())", owner, "hash-" + owner);
		return owner;
	}

	private MvcTestResult post(MockHttpSession session, String uri, String json) {
		var request = mvc.post()
			.uri(uri)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json);
		return (session == null ? request : request.session(session)).exchange();
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CREATED);
		try {
			return JsonPath.<Number>read(result.getResponse().getContentAsString(), "$.id").longValue();
		}
		catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

}
