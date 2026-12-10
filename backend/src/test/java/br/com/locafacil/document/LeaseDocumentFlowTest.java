package br.com.locafacil.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-004b")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LeaseDocumentFlowTest {

	private static final int MAX_BYTES = 10 * 1024 * 1024;

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@DisplayName("CA-004b.1: envia o PDF e o contrato passa a trazer nome, tamanho e data, sem o conteúdo")
	void uploadsPdf() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);
		assertThat(getLease(ana, lease)).containsEntry("document", null);

		assertThat(upload(ana, lease, "contrato-ana.pdf", pdf(1234))).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.filename").isEqualTo("contrato-ana.pdf");
			assertThat(json).extractingPath("$.sizeBytes").isEqualTo(1234);
			assertThat(json).extractingPath("$.uploadedAt").isNotNull();
		});

		@SuppressWarnings("unchecked")
		Map<String, Object> document = (Map<String, Object>) getLease(ana, lease).get("document");
		assertThat(document).containsOnlyKeys("filename", "sizeBytes", "uploadedAt")
			.containsEntry("filename", "contrato-ana.pdf")
			.containsEntry("sizeBytes", 1234);
		List<Map<String, Object>> list = JsonPath
			.read(contentOf(mvc.get().uri("/api/v1/leases").session(ana).exchange()), "$");
		assertThat(list.getFirst().get("document")).isEqualTo(document);
	}

	@Test
	@DisplayName("CA-004b.2: o GET devolve os mesmos bytes como PDF inline, com nosniff")
	void downloadsPdf() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);
		byte[] content = pdf(5000);
		assertThat(upload(ana, lease, "contrato.pdf", content)).hasStatusOk();

		MvcTestResult result = download(ana, lease);

		assertThat(result).hasStatusOk();
		assertThat(result).hasContentType(MediaType.APPLICATION_PDF);
		assertThat(result).headers()
			.hasValue("X-Content-Type-Options", "nosniff")
			.hasHeaderSatisfying(HttpHeaders.CONTENT_DISPOSITION,
					v -> assertThat(v.getFirst()).startsWith("inline").contains("contrato.pdf"));
		assertThat(result.getMvcResult().getResponse().getContentAsByteArray()).isEqualTo(content);
	}

	@Test
	@DisplayName("CA-004b.3: arquivo que não é PDF responde 400 DOCUMENT_NOT_PDF; sem arquivo, DOCUMENT_REQUIRED")
	void rejectsInvalidFiles() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);

		assertThat(upload(ana, lease, "contrato.pdf", "não sou um PDF".getBytes(StandardCharsets.UTF_8)))
			.hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.code").isEqualTo("DOCUMENT_NOT_PDF");
				assertThat(json).extractingPath("$.detail").isEqualTo("O arquivo precisa ser um PDF.");
			});
		assertThat(upload(ana, lease, "contrato.pdf", new byte[0])).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("DOCUMENT_REQUIRED");
		assertThat(mvc.put()
			.uri("/api/v1/leases/{id}/document", lease)
			.session(ana)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.MULTIPART_FORM_DATA)
			.exchange()).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.code").isEqualTo("DOCUMENT_REQUIRED");
				assertThat(json).extractingPath("$.detail").isEqualTo("Escolha o arquivo do contrato.");
			});

		assertThat(getLease(ana, lease)).containsEntry("document", null);
		assertThat(documentsOf(lease)).isZero();
	}

	@Test
	@DisplayName("CA-004b.4: mais de 10 MB responde 413 DOCUMENT_TOO_LARGE; exatamente 10 MB é aceito")
	void limitsSize() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);

		assertThat(upload(ana, lease, "grande.pdf", pdf(MAX_BYTES + 1))).hasStatus(HttpStatus.PAYLOAD_TOO_LARGE)
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.code").isEqualTo("DOCUMENT_TOO_LARGE");
				assertThat(json).extractingPath("$.detail").isEqualTo("O arquivo pode ter até 10 MB.");
			});
		assertThat(getLease(ana, lease)).containsEntry("document", null);

		assertThat(upload(ana, lease, "limite.pdf", pdf(MAX_BYTES))).hasStatusOk()
			.bodyJson()
			.extractingPath("$.sizeBytes")
			.isEqualTo(MAX_BYTES);
	}

	@Test
	@DisplayName("CA-004b.5: enviar outro PDF substitui o anterior, que é apagado")
	void replacesPdf() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);
		assertThat(upload(ana, lease, "v1.pdf", pdf(100))).hasStatusOk();
		long first = documentIdOf(lease);

		byte[] second = pdf(200);
		assertThat(upload(ana, lease, "v2.pdf", second)).hasStatusOk();

		assertThat(download(ana, lease).getMvcResult().getResponse().getContentAsByteArray()).isEqualTo(second);
		assertThat(getLease(ana, lease).get("document")).asInstanceOf(
				InstanceOfAssertFactories.MAP)
			.containsEntry("filename", "v2.pdf");
		assertThat(jdbc.queryForObject("select count(*) from documents where id = ?", Integer.class, first)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from document_contents where document_id = ?", Integer.class,
				first))
			.isZero();
		assertThat(documentsOf(lease)).isEqualTo(1);
	}

	@Test
	@DisplayName("CA-004b.6: remover o PDF responde 204, o contrato fica sem PDF e o arquivo é apagado")
	void removesPdf() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);
		assertThat(upload(ana, lease, "contrato.pdf", pdf(100))).hasStatusOk();

		assertThat(remove(ana, lease)).hasStatus(HttpStatus.NO_CONTENT);

		assertThat(getLease(ana, lease)).containsEntry("document", null);
		assertThat(download(ana, lease)).hasStatus(HttpStatus.NOT_FOUND)
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.code").isEqualTo("DOCUMENT_NOT_FOUND");
				assertThat(json).extractingPath("$.detail").isEqualTo("Este contrato não tem PDF.");
			});
		assertThat(remove(ana, lease)).hasStatus(HttpStatus.NOT_FOUND)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("DOCUMENT_NOT_FOUND");
		assertThat(documentsOf(lease)).isZero();
	}

	@Test
	@DisplayName("CA-004b.7: contrato encerrado aceita envio, leitura e remoção do PDF")
	void endedLease() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);
		assertThat(post(ana, "/api/v1/leases/" + lease + "/end", "{\"endedOn\": \"2027-06-30\"}"))
			.hasStatus2xxSuccessful();

		assertThat(upload(ana, lease, "antigo.pdf", pdf(100))).hasStatusOk();
		assertThat(download(ana, lease)).hasStatusOk();
		assertThat(remove(ana, lease)).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	@DisplayName("CA-004b.8: nome com caminho, acentos e aspas é guardado sem o caminho e volta em UTF-8")
	void sanitizesFilename() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);

		assertThat(upload(ana, lease, "../pastas\\docs/Contrato \"São Paulo\".pdf", pdf(100))).hasStatusOk()
			.bodyJson()
			.extractingPath("$.filename")
			.isEqualTo("Contrato \"São Paulo\".pdf");

		assertThat(download(ana, lease)).headers()
			.hasHeaderSatisfying(HttpHeaders.CONTENT_DISPOSITION,
					v -> assertThat(v.getFirst()).startsWith("inline")
						.contains("filename*=UTF-8''Contrato%20%22S%C3%A3o%20Paulo%22.pdf"));
	}

	@Test
	@DisplayName("CA-004b.9: contrato de outro locador responde 404 nas três rotas; sem sessão, 401")
	void ownerScoped() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = createLease(ana);
		assertThat(upload(ana, lease, "contrato.pdf", pdf(100))).hasStatusOk();
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");

		for (MvcTestResult result : List.of(upload(bruno, lease, "x.pdf", pdf(100)), download(bruno, lease),
				remove(bruno, lease))) {
			assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson()
				.extractingPath("$.code")
				.isEqualTo("LEASE_NOT_FOUND");
		}
		assertThat(getLease(ana, lease).get("document")).asInstanceOf(
				InstanceOfAssertFactories.MAP)
			.containsEntry("filename", "contrato.pdf");
		assertThat(mvc.get().uri("/api/v1/leases/{id}/document", lease)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.put()
			.uri("/api/v1/leases/{id}/document", lease)
			.multipart()
			.file(new MockMultipartFile("file", "x.pdf", "application/pdf", pdf(100)))
			.with(RealCsrf.token(mvc))).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	/** Começa com o cabeçalho de PDF e completa até {@code size} bytes. */
	private static byte[] pdf(int size) {
		byte[] header = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
		byte[] content = new byte[size];
		Arrays.fill(content, (byte) 'x');
		System.arraycopy(header, 0, content, 0, Math.min(header.length, size));
		return content;
	}

	private long createLease(MockHttpSession session) {
		long property = idOf(post(session, "/api/v1/properties", """
				{"type": "APARTMENT", "street": "Rua das Flores", "number": "120", "city": "Campinas", "state": "SP"}
				"""));
		long tenant = idOf(post(session, "/api/v1/tenants", "{\"name\": \"Carlos\"}"));
		return idOf(post(session, "/api/v1/leases", """
				{"propertyId": %d, "tenantId": %d, "rentAmount": 1500.00, "dueDay": 10, "startDate": "2027-01-15",
				 "durationMonths": 30, "adjustmentIndex": "IPCA"}
				""".formatted(property, tenant)));
	}

	private Map<String, Object> getLease(MockHttpSession session, long lease) {
		return JsonPath.read(contentOf(mvc.get().uri("/api/v1/leases/{id}", lease).session(session).exchange()), "$");
	}

	private MvcTestResult upload(MockHttpSession session, long lease, String filename, byte[] content) {
		return mvc.put()
			.uri("/api/v1/leases/{id}/document", lease)
			.multipart()
			.file(new MockMultipartFile("file", filename, "application/pdf", content))
			.session(session)
			.with(RealCsrf.token(mvc))
			.exchange();
	}

	private MvcTestResult download(MockHttpSession session, long lease) {
		return mvc.get().uri("/api/v1/leases/{id}/document", lease).session(session).exchange();
	}

	private MvcTestResult remove(MockHttpSession session, long lease) {
		return mvc.delete()
			.uri("/api/v1/leases/{id}/document", lease)
			.session(session)
			.with(RealCsrf.token(mvc))
			.exchange();
	}

	private long documentIdOf(long lease) {
		Long id = jdbc.queryForObject("select document_id from leases where id = ?", Long.class, lease);
		assertThat(id).isNotNull();
		return id;
	}

	/** Arquivos do locador do contrato; antes, confere que nenhum arquivo ficou sem conteúdo ou sem dono. */
	private int documentsOf(long lease) {
		assertThat(jdbc.queryForObject("""
				select count(*) from documents d
				where not exists (select 1 from document_contents c where c.document_id = d.id)""", Integer.class))
			.isZero();
		Integer count = jdbc.queryForObject(
				"select count(*) from documents where owner_id = (select owner_id from leases where id = ?)",
				Integer.class, lease);
		return count == null ? 0 : count;
	}

	private MvcTestResult post(MockHttpSession session, String uri, String json) {
		return mvc.post()
			.uri(uri)
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CREATED);
		return ((Number) JsonPath.read(contentOf(result), "$.id")).longValue();
	}

	private static String contentOf(MvcTestResult result) {
		try {
			return result.getMvcResult().getResponse().getContentAsString();
		}
		catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

}
