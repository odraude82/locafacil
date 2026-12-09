package br.com.locafacil.charge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import br.com.locafacil.MutableClock;
import br.com.locafacil.MutableClockConfiguration;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-005")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class })
class ChargeFlowTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

	private static final String PROPERTY = """
			{"nickname": "Apto Centro", "type": "APARTMENT", "street": "Rua das Flores", "number": "120",
			 "city": "Campinas", "state": "SP", "condoAmount": %s, "iptuAmount": 85.50}
			""";

	/** Exemplo da spec: 15/01/2027, 30 meses, dia 10, R$ 1.500 + condomínio R$ 420. */
	private static final String EXAMPLE = """
			"rentAmount": 1500.00, "dueDay": 10, "startDate": "2027-01-15", "durationMonths": 30,
			"adjustmentIndex": "IPCA", "chargeCondo": true
			""";

	@Autowired
	MockMvcTester mvc;

	@Autowired
	MutableClock clock;

	@Autowired
	ChargeGenerationJob job;

	@Autowired
	JdbcTemplate jdbc;

	MockHttpSession ana;

	@BeforeEach
	void setUp() {
		clock.setToday(TODAY);
		ana = TestOwners.signup(mvc, "Ana");
	}

	@Test
	@DisplayName("CA-005.5: ao criar o contrato, as parcelas da janela nascem PENDING com período, vencimento e composição")
	void createsChargesWithLease() {
		long lease = createLease(ana, createProperty(ana, "420.00"), EXAMPLE);

		List<Map<String, Object>> charges = charges(ana, lease);

		assertThat(charges).hasSize(10).allSatisfy(c -> assertThat(c).containsEntry("status", "PENDING"));
		assertThat(charges.getFirst()).containsEntry("referenceMonth", "2027-01-01")
			.containsEntry("periodStart", "2027-01-15")
			.containsEntry("periodEnd", "2027-02-14")
			.containsEntry("dueDate", "2027-02-10")
			.containsEntry("rentAmount", 1500.0)
			.containsEntry("condoAmount", 420.0)
			.containsEntry("iptuAmount", 0.0)
			.containsEntry("amount", 1920.0);
		assertThat(charges.getLast()).containsEntry("dueDate", "2027-11-10");
	}

	@Test
	@DisplayName("CA-005.6: o job cria só a parcela que entrou na janela; rodar de novo não cria nada")
	void jobExtendsWindowIdempotently() {
		long lease = createLease(ana, createProperty(ana, "420.00"), EXAMPLE);

		clock.setToday(LocalDate.of(2027, 1, 5));
		job.generateDaily();
		job.generateDaily();

		List<Map<String, Object>> charges = charges(ana, lease);
		assertThat(charges).hasSize(11);
		assertThat(charges.getLast()).containsEntry("dueDate", "2027-12-10").containsEntry("amount", 1920.0);
	}

	@Test
	@DisplayName("CA-005.7: o job não passa do prazo do contrato")
	void jobStopsAtLeaseEnd() {
		long lease = createLease(ana, createProperty(ana, "null"), EXAMPLE.replace("\"durationMonths\": 30",
				"\"durationMonths\": 6"));
		assertThat(charges(ana, lease)).hasSize(6);

		for (var day : List.of(LocalDate.of(2027, 6, 1), LocalDate.of(2027, 12, 1), LocalDate.of(2028, 6, 1))) {
			clock.setToday(day);
			job.generateDaily();
		}

		assertThat(charges(ana, lease)).hasSize(6).last().satisfies(c -> assertThat(c).containsEntry("dueDate", "2027-07-10"));
	}

	@Test
	@DisplayName("CA-005.8: editar o contrato recalcula as parcelas pendentes a partir de hoje, não as em atraso")
	void editRecalculatesFutureCharges() {
		long property = createProperty(ana, "420.00");
		// Início no passado: a parcela de novembro venceu em 05/12/2026 e está em atraso.
		long lease = createLease(ana, property, """
				"rentAmount": 1500.00, "dueDay": 5, "startDate": "2026-11-01", "durationMonths": 30,
				"adjustmentIndex": "IPCA"
				""");

		assertThat(updateLease(ana, lease, """
				{"rentAmount": 1600.00, "dueDay": 20, "startDate": "2026-11-01", "durationMonths": 30,
				 "adjustmentIndex": "IPCA", "chargeCondo": true}
				""")).hasStatusOk();

		List<Map<String, Object>> charges = charges(ana, lease);
		assertThat(charges.getFirst()).containsEntry("dueDate", "2026-12-05")
			.containsEntry("amount", 1500.0)
			.containsEntry("status", "PENDING");
		assertThat(charges.subList(1, charges.size())).isNotEmpty().allSatisfy(c -> {
			assertThat(c).containsEntry("amount", 2020.0).containsEntry("condoAmount", 420.0);
			assertThat((String) c.get("dueDate")).endsWith("-20");
		});
	}

	@Test
	@DisplayName("CA-005.9: reduzir o prazo cancela as parcelas futuras além do novo prazo")
	void shorterTermCancelsCharges() {
		long lease = createLease(ana, createProperty(ana, "420.00"), EXAMPLE);

		assertThat(updateLease(ana, lease, "{" + EXAMPLE.replace("\"durationMonths\": 30", "\"durationMonths\": 3")
				+ "}")).hasStatusOk();

		List<Map<String, Object>> charges = charges(ana, lease);
		assertThat(charges).filteredOn(c -> "PENDING".equals(c.get("status")))
			.extracting(c -> c.get("dueDate"))
			.containsExactly("2027-02-10", "2027-03-10", "2027-04-10");
		assertThat(charges).filteredOn(c -> "CANCELED".equals(c.get("status"))).hasSize(7);
	}

	@Test
	@DisplayName("CA-005.10: mudar o condomínio do imóvel recalcula as parcelas futuras do contrato ativo")
	void propertyCondoChangeRecalculates() {
		long property = createProperty(ana, "420.00");
		long lease = createLease(ana, property, EXAMPLE);

		assertThat(mvc.put()
			.uri("/api/v1/properties/{id}", property)
			.session(ana)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(PROPERTY.formatted("500.00"))).hasStatusOk();

		assertThat(charges(ana, lease)).hasSize(10)
			.allSatisfy(c -> assertThat(c).containsEntry("condoAmount", 500.0).containsEntry("amount", 2000.0));
	}

	@Test
	@DisplayName("CA-005.11: encerrar cancela as parcelas de períodos que começam depois; o job não cria novas")
	void endingCancelsLaterPeriods() {
		long lease = createLease(ana, createProperty(ana, "420.00"), EXAMPLE);

		assertThat(post(ana, "/api/v1/leases/" + lease + "/end", "{\"endedOn\": \"2027-06-30\"}")).hasStatusOk();

		List<Map<String, Object>> charges = charges(ana, lease);
		assertThat(charges).filteredOn(c -> "PENDING".equals(c.get("status")))
			.hasSize(6)
			.last()
			.satisfies(c -> assertThat(c).containsEntry("periodStart", "2027-06-15").containsEntry("dueDate", "2027-07-10"));
		assertThat(charges).filteredOn(c -> "CANCELED".equals(c.get("status")))
			.extracting(c -> c.get("periodStart"))
			.containsExactly("2027-07-15", "2027-08-15", "2027-09-15", "2027-10-15");

		clock.setToday(LocalDate.of(2027, 3, 1));
		job.generateDaily();
		assertThat(charges(ana, lease)).hasSize(10);
	}

	@Test
	@DisplayName("CA-005.12: parcela pendente vencida volta com overdue = true")
	void overdueIsComputed() {
		long lease = createLease(ana, createProperty(ana, "null"), """
				"rentAmount": 1500.00, "dueDay": 5, "startDate": "2026-11-01", "durationMonths": 30,
				"adjustmentIndex": "NONE"
				""");

		List<Map<String, Object>> charges = charges(ana, lease);
		assertThat(charges.getFirst()).containsEntry("dueDate", "2026-12-05").containsEntry("overdue", true);
		assertThat(charges.subList(1, charges.size())).allSatisfy(c -> assertThat(c).containsEntry("overdue", false));

		clock.setToday(LocalDate.of(2026, 12, 5));
		assertThat(charges(ana, lease).getFirst()).containsEntry("overdue", false);
	}

	@Test
	@DisplayName("CA-005.13: parcelas de outro locador respondem 404; sem sessão, 401")
	void chargesAreOwnerScoped() {
		long lease = createLease(ana, createProperty(ana, "null"), EXAMPLE);
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");

		assertThat(mvc.get().uri("/api/v1/leases/{id}/charges", lease).session(bruno))
			.hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.get().uri("/api/v1/leases/{id}/charges", lease)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("CA-005.14: o banco recusa duas parcelas com a mesma competência no mesmo contrato")
	void uniqueReferenceMonthPerLease() {
		long lease = createLease(ana, createProperty(ana, "null"), EXAMPLE);
		job.generateDaily();
		assertThat(charges(ana, lease)).hasSize(10);

		assertThatThrownBy(() -> jdbc.update("""
				insert into charges (owner_id, lease_id, reference_month, period_start, period_end, due_date,
				  rent_amount, condo_amount, iptu_amount, amount, status, created_at)
				select owner_id, lease_id, reference_month, period_start, period_end, due_date,
				  rent_amount, condo_amount, iptu_amount, amount, status, now()
				from charges where lease_id = ? limit 1
				""", lease)).isInstanceOf(DataIntegrityViolationException.class);
	}

	private long createProperty(MockHttpSession session, String condo) {
		return idOf(post(session, "/api/v1/properties", PROPERTY.formatted(condo)));
	}

	private long createLease(MockHttpSession session, long propertyId, String fields) {
		long tenant = idOf(post(session, "/api/v1/tenants", "{\"name\": \"Carlos\"}"));
		return idOf(post(session, "/api/v1/leases",
				"{\"propertyId\": %d, \"tenantId\": %d, %s}".formatted(propertyId, tenant, fields)));
	}

	private MvcTestResult updateLease(MockHttpSession session, long id, String json) {
		return mvc.put()
			.uri("/api/v1/leases/{id}", id)
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)
			.exchange();
	}

	private List<Map<String, Object>> charges(MockHttpSession session, long leaseId) {
		MvcTestResult result = mvc.get().uri("/api/v1/leases/{id}/charges", leaseId).session(session).exchange();
		assertThat(result).hasStatusOk();
		return JsonPath.read(contentOf(result), "$");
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
