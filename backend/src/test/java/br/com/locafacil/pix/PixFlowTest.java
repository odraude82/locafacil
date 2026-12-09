package br.com.locafacil.pix;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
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
import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-006")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, MutableClockConfiguration.class })
class PixFlowTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void setUp() {
		clock.setToday(LocalDate.of(2026, 12, 8));
	}

	@Test
	@DisplayName("CA-006.7: Pix da parcela pendente com chave, valor, txid, descrição, CRC válido e QR em SVG")
	void generatesPixForPendingCharge() {
		MockHttpSession ana = ownerWithPixKey("José da Conceição");
		long chargeId = firstChargeOf(ana);

		MvcTestResult result = pix(ana, chargeId);

		assertThat(result).hasStatusOk();
		String payload = JsonPath.read(contentOf(result), "$.payload");
		assertThat(payload).isEqualTo(new PixPayload("+5511987654321", "JOSE DA CONCEICAO", "CAMPINAS",
				new BigDecimal("1920.00"), "LF" + chargeId, "Aluguel 01/2027")
			.encode());
		assertThat(payload).contains("+5511987654321", "54071920.00", "0215Aluguel 01/2027",
				"5917JOSE DA CONCEICAO", "6008CAMPINAS", "LF" + chargeId);
		String body = payload.substring(0, payload.length() - 4);
		assertThat(payload).endsWith(PixPayload.crc16(body));
		assertThat(result).bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.amount").isEqualTo(1920.0);
			assertThat(json).extractingPath("$.pixKey").isEqualTo("+5511987654321");
			assertThat(json).extractingPath("$.pixKeyType").isEqualTo("PHONE");
			assertThat(json).extractingPath("$.qrCodeSvg").asString().startsWith("<svg");
		});
	}

	@Test
	@DisplayName("CA-006.8: parcela paga ou cancelada não tem Pix (409)")
	void onlyPendingCharges() {
		MockHttpSession ana = ownerWithPixKey("Ana Souza");
		long chargeId = firstChargeOf(ana);

		jdbc.update("update charges set status = 'PAID', paid_at = date '2026-12-08', paid_amount = 1920 where id = ?",
				chargeId);
		assertThat(pix(ana, chargeId)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("CHARGE_NOT_PENDING");

		jdbc.update("update charges set status = 'CANCELED', paid_at = null, paid_amount = null where id = ?", chargeId);
		assertThat(pix(ana, chargeId)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("CHARGE_NOT_PENDING");
	}

	@Test
	@DisplayName("CA-006.9: locador sem chave Pix recebe 409 PIX_KEY_MISSING")
	void requiresPixKey() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long chargeId = firstChargeOf(ana);

		assertThat(pix(ana, chargeId)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("PIX_KEY_MISSING");
	}

	@Test
	@DisplayName("CA-006.10: Pix de parcela de outro locador responde 404; sem sessão, 401")
	void ownerScoped() {
		MockHttpSession ana = ownerWithPixKey("Ana Souza");
		long chargeId = firstChargeOf(ana);
		MockHttpSession bruno = ownerWithPixKey("Bruno Lima");

		assertThat(pix(bruno, chargeId)).hasStatus(HttpStatus.NOT_FOUND)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("CHARGE_NOT_FOUND");
		assertThat(mvc.get().uri("/api/v1/charges/{id}/pix", chargeId)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private MockHttpSession ownerWithPixKey(String name) {
		MockHttpSession session = TestOwners.signup(mvc, name);
		assertThat(mvc.put()
			.uri("/api/v1/owners/me")
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"name": "%s", "pixKeyType": "PHONE", "pixKey": "(11) 98765-4321"}
					""".formatted(name))).hasStatusOk();
		return session;
	}

	/** Contrato de 15/01/2027, R$ 1.500 + condomínio R$ 420, imóvel em Campinas: 1ª parcela jan/2027. */
	private long firstChargeOf(MockHttpSession session) {
		long property = idOf(post(session, "/api/v1/properties", """
				{"type": "APARTMENT", "street": "Rua das Flores", "number": "120", "city": "Campinas",
				 "state": "SP", "condoAmount": 420.00}
				"""));
		long tenant = idOf(post(session, "/api/v1/tenants", "{\"name\": \"Carlos\"}"));
		long lease = idOf(post(session, "/api/v1/leases", """
				{"propertyId": %d, "tenantId": %d, "rentAmount": 1500.00, "dueDay": 10,
				 "startDate": "2027-01-15", "durationMonths": 30, "adjustmentIndex": "IPCA", "chargeCondo": true}
				""".formatted(property, tenant)));
		MvcTestResult charges = mvc.get().uri("/api/v1/leases/{id}/charges", lease).session(session).exchange();
		List<Map<String, Object>> list = JsonPath.read(contentOf(charges), "$");
		return ((Number) list.getFirst().get("id")).longValue();
	}

	private MvcTestResult pix(MockHttpSession session, long chargeId) {
		return mvc.get().uri("/api/v1/charges/{id}/pix", chargeId).session(session).exchange();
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
