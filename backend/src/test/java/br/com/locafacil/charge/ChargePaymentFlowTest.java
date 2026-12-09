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

@Tag("spec-007")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class })
class ChargePaymentFlowTest {

	/** Hoje: a 1ª parcela (vence 10/02/2027) está a vencer. */
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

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
	@DisplayName("CA-007.5: registrar o pagamento deixa a parcela PAID com data e valor, também na lista")
	void marksAsPaid() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		Lease lease = leaseOf(ana);

		MvcTestResult result = pay(ana, lease.firstChargeId(), "2026-12-05", "1920.00");

		assertThat(result).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.id").isEqualTo((int) lease.firstChargeId());
			assertThat(json).extractingPath("$.status").isEqualTo("PAID");
			assertThat(json).extractingPath("$.paidAt").isEqualTo("2026-12-05");
			assertThat(json).extractingPath("$.paidAmount").isEqualTo(1920.0);
			assertThat(json).extractingPath("$.overdue").isEqualTo(false);
		});
		Map<String, Object> listed = chargesOf(ana, lease.id()).getFirst();
		assertThat(listed).containsEntry("status", "PAID").containsEntry("paidAt", "2026-12-05");
	}

	@Test
	@DisplayName("CA-007.6: parcela em atraso pode ser paga e deixa de estar em atraso")
	void paysOverdueCharge() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		Lease lease = leaseOf(ana);
		clock.setToday(LocalDate.of(2027, 2, 25));
		assertThat(chargesOf(ana, lease.id()).getFirst()).containsEntry("overdue", true);

		assertThat(pay(ana, lease.firstChargeId(), "2027-02-25", "2121.60")).hasStatusOk()
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.status").isEqualTo("PAID");
				assertThat(json).extractingPath("$.overdue").isEqualTo(false);
			});
	}

	@Test
	@DisplayName("CA-007.7: data futura, valor zero ou negativo, ou campos ausentes respondem 400")
	void validatesPayment() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long chargeId = leaseOf(ana).firstChargeId();

		assertThat(pay(ana, chargeId, "2026-12-09", "1920.00")).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.code").isEqualTo("VALIDATION_ERROR");
				assertThat(json).extractingPath("$.errors.paidAt")
					.isEqualTo("A data do pagamento não pode ser futura.");
			});
		for (String amount : List.of("0", "-10.00")) {
			assertThat(pay(ana, chargeId, "2026-12-08", amount)).hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson()
				.extractingPath("$.errors.paidAmount")
				.isEqualTo("Informe um valor maior que zero.");
		}
		assertThat(post(ana, "/api/v1/charges/" + chargeId + "/payment", "{}")).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.errors.paidAt").isEqualTo("Informe a data do pagamento.");
				assertThat(json).extractingPath("$.errors.paidAmount").isEqualTo("Informe o valor recebido.");
			});
		assertThat(chargesOf(ana, leaseOf(ana).id()).getFirst()).containsEntry("status", "PENDING");
	}

	@Test
	@DisplayName("CA-007.8: registrar pagamento de parcela paga ou cancelada responde 409")
	void onlyPendingCanBePaid() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long chargeId = leaseOf(ana).firstChargeId();
		assertThat(pay(ana, chargeId, "2026-12-08", "1920.00")).hasStatusOk();

		assertThat(pay(ana, chargeId, "2026-12-08", "1920.00")).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("CHARGE_NOT_PENDING");

		jdbc.update("update charges set status = 'CANCELED', paid_at = null, paid_amount = null where id = ?",
				chargeId);
		assertThat(pay(ana, chargeId, "2026-12-08", "1920.00")).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("CHARGE_NOT_PENDING");
	}

	@Test
	@DisplayName("CA-007.9: valor recebido diferente do sugerido é aceito e a parcela fica PAID")
	void acceptsDifferentAmount() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		Lease lease = leaseOf(ana);
		List<Map<String, Object>> charges = chargesOf(ana, lease.id());
		long first = ((Number) charges.get(0).get("id")).longValue();
		long second = ((Number) charges.get(1).get("id")).longValue();

		assertThat(pay(ana, first, "2026-12-08", "1800.00")).hasStatusOk()
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.status").isEqualTo("PAID");
				assertThat(json).extractingPath("$.paidAmount").isEqualTo(1800.0);
			});
		assertThat(pay(ana, second, "2026-12-08", "2000.50")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.paidAmount")
			.isEqualTo(2000.5);
	}

	@Test
	@DisplayName("CA-007.10: desfazer o pagamento volta a parcela a PENDING; parcela não paga responde 409")
	void undoesPayment() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		Lease lease = leaseOf(ana);
		long chargeId = lease.firstChargeId();
		Map<String, Object> before = chargesOf(ana, lease.id()).getFirst();
		assertThat(pay(ana, chargeId, "2026-12-08", "1920.00")).hasStatusOk();

		assertThat(undo(ana, chargeId)).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.status").isEqualTo("PENDING");
			assertThat(json).extractingPath("$.paidAt").isNull();
			assertThat(json).extractingPath("$.paidAmount").isNull();
		});
		assertThat(chargesOf(ana, lease.id()).getFirst()).isEqualTo(before);

		assertThat(undo(ana, chargeId)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("CHARGE_NOT_PAID");
	}

	@Test
	@DisplayName("CA-007.11: amount-due devolve atraso, multa, juros e total na data pedida e hoje")
	void amountDue() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long chargeId = leaseOf(ana).firstChargeId();

		assertThat(mvc.get()
			.uri("/api/v1/charges/{id}/amount-due?date=2027-02-25", chargeId)
			.session(ana)
			.exchange()).hasStatusOk().bodyJson().satisfies(json -> {
				assertThat(json).extractingPath("$.date").isEqualTo("2027-02-25");
				assertThat(json).extractingPath("$.daysLate").isEqualTo(15);
				assertThat(json).extractingPath("$.amount").isEqualTo(1920.0);
				assertThat(json).extractingPath("$.lateFee").isEqualTo(192.0);
				assertThat(json).extractingPath("$.interest").isEqualTo(9.6);
				assertThat(json).extractingPath("$.total").isEqualTo(2121.6);
			});
		assertThat(mvc.get().uri("/api/v1/charges/{id}/amount-due", chargeId).session(ana).exchange()).hasStatusOk()
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.date").isEqualTo("2026-12-08");
				assertThat(json).extractingPath("$.daysLate").isEqualTo(0);
				assertThat(json).extractingPath("$.total").isEqualTo(1920.0);
			});
	}

	@Test
	@DisplayName("CA-007.12: parcela pendente de contrato encerrado pode ser paga")
	void paysChargeOfEndedLease() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		Lease lease = leaseOf(ana);
		assertThat(post(ana, "/api/v1/leases/" + lease.id() + "/end", "{\"endedOn\": \"2027-01-31\"}"))
			.hasStatus2xxSuccessful();
		assertThat(chargesOf(ana, lease.id()).getFirst()).containsEntry("status", "PENDING");

		assertThat(pay(ana, lease.firstChargeId(), "2026-12-08", "1920.00")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("PAID");
	}

	@Test
	@DisplayName("CA-007.13: o banco recusa PAID sem data ou valor e PENDING com data ou valor")
	void databaseKeepsPaymentConsistent() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long chargeId = leaseOf(ana).firstChargeId();

		assertThatThrownBy(() -> jdbc.update("update charges set status = 'PAID' where id = ?", chargeId))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update(
				"update charges set status = 'PAID', paid_at = date '2026-12-08' where id = ?", chargeId))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update("update charges set paid_amount = 10 where id = ?", chargeId))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("CA-007.14: parcela de outro locador responde 404 nas três rotas; sem sessão, 401")
	void ownerScoped() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long chargeId = leaseOf(ana).firstChargeId();
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");

		for (MvcTestResult result : List.of(pay(bruno, chargeId, "2026-12-08", "1920.00"), undo(bruno, chargeId),
				mvc.get().uri("/api/v1/charges/{id}/amount-due", chargeId).session(bruno).exchange())) {
			assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson()
				.extractingPath("$.code")
				.isEqualTo("CHARGE_NOT_FOUND");
		}
		assertThat(chargesOf(ana, leaseOf(ana).id()).getFirst()).containsEntry("status", "PENDING");
		assertThat(mvc.get().uri("/api/v1/charges/{id}/amount-due", chargeId)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.post()
			.uri("/api/v1/charges/{id}/payment", chargeId)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"paidAt\": \"2026-12-08\", \"paidAmount\": 1920.00}")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private record Lease(long id, long firstChargeId) {
	}

	/**
	 * Contrato de 15/01/2027, R$ 1.500 + condomínio R$ 420, multa 10% e juros 1% ao mês: 1ª parcela de
	 * R$ 1.920,00 vence em 10/02/2027 (exemplo da spec). Um contrato por locador nos testes.
	 */
	private Lease leaseOf(MockHttpSession session) {
		List<Map<String, Object>> existing = JsonPath
			.read(contentOf(mvc.get().uri("/api/v1/leases").session(session).exchange()), "$");
		long lease;
		if (existing.isEmpty()) {
			long property = idOf(post(session, "/api/v1/properties", """
					{"type": "APARTMENT", "street": "Rua das Flores", "number": "120", "city": "Campinas",
					 "state": "SP", "condoAmount": 420.00}
					"""));
			long tenant = idOf(post(session, "/api/v1/tenants", "{\"name\": \"Carlos\"}"));
			lease = idOf(post(session, "/api/v1/leases", """
					{"propertyId": %d, "tenantId": %d, "rentAmount": 1500.00, "dueDay": 10,
					 "startDate": "2027-01-15", "durationMonths": 30, "adjustmentIndex": "IPCA", "chargeCondo": true,
					 "lateFeePct": 10.00, "monthlyInterestPct": 1.00}
					""".formatted(property, tenant)));
		}
		else {
			lease = ((Number) existing.getFirst().get("id")).longValue();
		}
		long firstCharge = ((Number) chargesOf(session, lease).getFirst().get("id")).longValue();
		return new Lease(lease, firstCharge);
	}

	private List<Map<String, Object>> chargesOf(MockHttpSession session, long leaseId) {
		return JsonPath.read(contentOf(mvc.get().uri("/api/v1/leases/{id}/charges", leaseId).session(session).exchange()),
				"$");
	}

	private MvcTestResult pay(MockHttpSession session, long chargeId, String paidAt, String paidAmount) {
		return post(session, "/api/v1/charges/" + chargeId + "/payment", """
				{"paidAt": "%s", "paidAmount": %s}
				""".formatted(paidAt, paidAmount));
	}

	private MvcTestResult undo(MockHttpSession session, long chargeId) {
		return mvc.delete()
			.uri("/api/v1/charges/{id}/payment", chargeId)
			.session(session)
			.with(RealCsrf.token(mvc))
			.exchange();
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
