package br.com.locafacil.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import br.com.locafacil.MutableClock;
import br.com.locafacil.MutableClockConfiguration;
import br.com.locafacil.TestOwners;
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-008")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class })
class DashboardFlowTest {

	/** Hoje do exemplo da spec. */
	private static final LocalDate TODAY = LocalDate.of(2027, 3, 15);

	@Autowired
	MockMvcTester mvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void setUp() {
		clock.setToday(TODAY);
	}

	@Test
	@DisplayName("CA-008.1: recebido no mês soma os pagamentos do mês atual, de qualquer competência")
	void receivedThisMonth() {
		Example example = example();

		assertThat(dashboard(example.session())).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.today").isEqualTo("2027-03-15");
			assertThat(json).extractingPath("$.received.month").isEqualTo("2027-03-01");
			assertThat(json).extractingPath("$.received.total").isEqualTo(3170.0);
			assertThat(json).extractingPath("$.received.count").isEqualTo(2);
		});
	}

	@Test
	@DisplayName("CA-008.2: em atraso lista as pendentes vencidas, da mais antiga, com total e dias de atraso")
	void overdue() {
		Example example = example();
		// Mais uma vencida, mais antiga que a de 05/03: desfaz o pagamento de 10/02.
		undo(example.session(), example.apto().get(0));

		String body = contentOf(dashboard(example.session()));

		assertThat((Double) JsonPath.read(body, "$.overdue.total")).isEqualTo(3120.0);
		assertThat((Integer) JsonPath.read(body, "$.overdue.count")).isEqualTo(2);
		List<Map<String, Object>> charges = JsonPath.read(body, "$.overdue.charges");
		assertThat(charges).extracting(c -> c.get("dueDate")).containsExactly("2027-02-10", "2027-03-05");
		assertThat(charges).extracting(c -> c.get("daysLate")).containsExactly(33, 10);
		assertThat(charges).extracting(c -> c.get("overdue")).containsOnly(true);
		assertThat(charges.get(1)).containsEntry("id", (int) (long) example.casa().get(1))
			.containsEntry("amount", 1200.0)
			.containsEntry("status", "PENDING");
	}

	@Test
	@DisplayName("CA-008.3: próximos vencimentos vão de hoje a hoje + 29 dias; a que vence hoje está aqui")
	void upcoming() {
		Example example = example();

		String body = contentOf(dashboard(example.session()));
		assertThat((String) JsonPath.read(body, "$.upcoming.from")).isEqualTo("2027-03-15");
		assertThat((String) JsonPath.read(body, "$.upcoming.to")).isEqualTo("2027-04-13");
		List<Map<String, Object>> charges = JsonPath.read(body, "$.upcoming.charges");
		assertThat(charges).extracting(c -> c.get("dueDate"))
			.containsExactly("2027-03-20", "2027-04-05", "2027-04-10");
		assertThat(charges).extracting(c -> c.get("amount")).containsExactly(800.0, 1200.0, 1920.0);
		assertThat(charges).extracting(c -> c.get("overdue")).containsOnly(false);

		clock.setToday(LocalDate.of(2027, 3, 20));
		String onDueDay = contentOf(dashboard(example.session()));
		assertThat((List<String>) JsonPath.read(onDueDay, "$.upcoming.charges[*].dueDate"))
			.containsExactly("2027-03-20", "2027-04-05", "2027-04-10");
		assertThat((List<String>) JsonPath.read(onDueDay, "$.overdue.charges[*].dueDate"))
			.containsExactly("2027-03-05");
	}

	@Test
	@DisplayName("CA-008.4: canceladas não aparecem; pendente de contrato encerrado aparece")
	void canceledAndEndedLeases() {
		Example example = example();
		// Sala 302 encerrada em 28/02: a parcela de fevereiro (vence 20/03) continua devida.
		assertThat(post(example.session(), "/api/v1/leases/" + example.salaLeaseId() + "/end",
				"{\"endedOn\": \"2027-02-28\"}"))
			.hasStatus2xxSuccessful();
		// Casa Jardim: as parcelas de 05/03 (em atraso) e 05/04 (próxima) canceladas à mão.
		jdbc.update("update charges set status = 'CANCELED' where id in (?, ?)", example.casa().get(1),
				example.casa().get(2));

		String body = contentOf(dashboard(example.session()));

		assertThat((Integer) JsonPath.read(body, "$.overdue.count")).isZero();
		assertThat((Double) JsonPath.read(body, "$.overdue.total")).isZero();
		assertThat((List<String>) JsonPath.read(body, "$.upcoming.charges[*].dueDate"))
			.containsExactly("2027-03-20", "2027-04-10");
	}

	@Test
	@DisplayName("CA-008.5: cada parcela traz o contrato, o imóvel (apelido ou endereço) e o inquilino")
	void identifiesCharges() {
		Example example = example();

		String body = contentOf(dashboard(example.session()));

		Map<String, Object> overdue = JsonPath.read(body, "$.overdue.charges[0]");
		assertThat(overdue).containsEntry("leaseId", (int) example.casaLeaseId())
			.containsEntry("propertyLabel", "Casa Jardim")
			.containsEntry("tenantName", "Bruno")
			.containsEntry("referenceMonth", "2027-02-01");
		List<Map<String, Object>> upcoming = JsonPath.read(body, "$.upcoming.charges");
		assertThat(upcoming).extracting(c -> c.get("propertyLabel"))
			.containsExactly("Rua das Palmeiras, 302", "Casa Jardim", "Apto Centro");
		assertThat(upcoming).extracting(c -> c.get("tenantName")).containsExactly("Carla", "Bruno", "Ana");
		assertThat(upcoming.getFirst()).containsEntry("leaseId", (int) example.salaLeaseId());
	}

	@Test
	@DisplayName("CA-008.6: locador sem contratos recebe o painel zerado e com listas vazias")
	void emptyDashboard() {
		MockHttpSession dora = TestOwners.signup(mvc, "Dora");

		assertThat(dashboard(dora)).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.received.total").isEqualTo(0.0);
			assertThat(json).extractingPath("$.received.count").isEqualTo(0);
			assertThat(json).extractingPath("$.overdue.total").isEqualTo(0.0);
			assertThat(json).extractingPath("$.overdue.count").isEqualTo(0);
			assertThat(json).extractingPath("$.overdue.charges").asArray().isEmpty();
			assertThat(json).extractingPath("$.upcoming.charges").asArray().isEmpty();
		});
	}

	@Test
	@DisplayName("CA-008.7: parcelas de outro locador não entram no painel; sem sessão, 401")
	void ownerScoped() {
		example();
		MockHttpSession eva = TestOwners.signup(mvc, "Eva");

		assertThat(dashboard(eva)).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.received.count").isEqualTo(0);
			assertThat(json).extractingPath("$.overdue.count").isEqualTo(0);
			assertThat(json).extractingPath("$.upcoming.charges").asArray().isEmpty();
		});
		assertThat(mvc.get().uri("/api/v1/dashboard")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	/** Ids das parcelas de cada contrato, em ordem de vencimento. */
	private record Example(MockHttpSession session, long casaLeaseId, long salaLeaseId, List<Long> apto,
			List<Long> casa) {
	}

	/**
	 * Exemplo da spec: Apto Centro (Ana, dia 10, R$ 1.920), Casa Jardim (Bruno, dia 5, R$ 1.200) e Sala 302
	 * sem apelido (Carla, dia 20, R$ 800). Pagamentos em 25/02 (10/02 do Apto), 12/03 (10/03 do Apto) e 08/03
	 * (05/02 da Casa). Deixa o relógio em 15/03/2027.
	 */
	private Example example() {
		clock.setToday(LocalDate.of(2027, 1, 20));
		MockHttpSession session = TestOwners.signup(mvc, "Dono");
		long apto = lease(session, "\"Apto Centro\"", "Rua A", "Ana", "1920.00", 10, "2027-01-15");
		long casa = lease(session, "\"Casa Jardim\"", "Rua B", "Bruno", "1200.00", 5, "2027-01-01");
		long sala = lease(session, "null", "Rua das Palmeiras", "Carla", "800.00", 20, "2027-02-01");
		List<Long> aptoCharges = chargeIds(session, apto);
		List<Long> casaCharges = chargeIds(session, casa);

		clock.setToday(LocalDate.of(2027, 2, 25));
		pay(session, aptoCharges.get(0), "2027-02-25", "2121.60");
		clock.setToday(TODAY);
		pay(session, aptoCharges.get(1), "2027-03-12", "1920.00");
		pay(session, casaCharges.get(0), "2027-03-08", "1250.00");
		return new Example(session, casa, sala, aptoCharges, casaCharges);
	}

	private long lease(MockHttpSession session, String nickname, String street, String tenantName, String rent,
			int dueDay, String startDate) {
		String number = street.equals("Rua das Palmeiras") ? "302" : "10";
		long property = idOf(post(session, "/api/v1/properties", """
				{"nickname": %s, "type": "APARTMENT", "street": "%s", "number": "%s", "city": "Campinas",
				 "state": "SP"}
				""".formatted(nickname, street, number)));
		long tenant = idOf(post(session, "/api/v1/tenants", "{\"name\": \"%s\"}".formatted(tenantName)));
		return idOf(post(session, "/api/v1/leases", """
				{"propertyId": %d, "tenantId": %d, "rentAmount": %s, "dueDay": %d, "startDate": "%s",
				 "durationMonths": 12, "adjustmentIndex": "IPCA"}
				""".formatted(property, tenant, rent, dueDay, startDate)));
	}

	private List<Long> chargeIds(MockHttpSession session, long leaseId) {
		List<Number> ids = JsonPath
			.read(contentOf(mvc.get().uri("/api/v1/leases/{id}/charges", leaseId).session(session).exchange()), "$[*].id");
		return ids.stream().map(Number::longValue).toList();
	}

	private MvcTestResult dashboard(MockHttpSession session) {
		return mvc.get().uri("/api/v1/dashboard").session(session).exchange();
	}

	private void pay(MockHttpSession session, long chargeId, String paidAt, String paidAmount) {
		assertThat(post(session, "/api/v1/charges/" + chargeId + "/payment", """
				{"paidAt": "%s", "paidAmount": %s}
				""".formatted(paidAt, paidAmount))).hasStatusOk();
	}

	private void undo(MockHttpSession session, long chargeId) {
		assertThat(mvc.delete()
			.uri("/api/v1/charges/{id}/payment", chargeId)
			.session(session)
			.with(RealCsrf.token(mvc))
			.exchange()).hasStatusOk();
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
