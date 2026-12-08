package br.com.locafacil.lease;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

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

import br.com.locafacil.RealCsrf;
import br.com.locafacil.TestOwners;
import br.com.locafacil.TestcontainersConfiguration;

@Tag("spec-004")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LeaseFlowTest {

	private static final String TERMS = """
			"rentAmount": 1500.00, "dueDay": 10, "startDate": "2027-01-15", "durationMonths": 30,
			"adjustmentIndex": "IPCA", "lateFeePct": 10, "monthlyInterestPct": 1
			""";

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@DisplayName("CA-004.1: cria contrato ativo com término calculado e resumos de imóvel e inquilino")
	void createsLease() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = createProperty(ana);
		long tenant = createTenant(ana, "Carlos Pereira");

		MvcTestResult result = createLease(ana, property, tenant, TERMS);

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).headers().containsHeader("Location");
		assertThat(result).bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.status").isEqualTo("ACTIVE");
			assertThat(json).extractingPath("$.endDate").isEqualTo("2029-07-14");
			assertThat(json).extractingPath("$.rentAmount").isEqualTo(1500.0);
			assertThat(json).extractingPath("$.dueDay").isEqualTo(10);
			assertThat(json).extractingPath("$.adjustmentIndex").isEqualTo("IPCA");
			assertThat(json).extractingPath("$.property.id").isEqualTo((int) property);
			assertThat(json).extractingPath("$.property.title").isEqualTo("Apto Centro");
			assertThat(json).extractingPath("$.tenant.name").isEqualTo("Carlos Pereira");
			assertThat(json).extractingPath("$.endedOn").isNull();
		});
		assertThat(ids(list(ana, "ACTIVE"))).containsExactly(idOf(result));
	}

	@Test
	@DisplayName("CA-004.2: recusa valor, dia, prazo, índice e início inválidos; aceita início no passado")
	void rejectsInvalidTerms() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = createProperty(ana);
		long tenant = createTenant(ana, "Carlos");

		MvcTestResult invalid = createLease(ana, property, tenant, """
				"rentAmount": 0, "dueDay": 32, "durationMonths": 121
				""");
		assertThat(invalid).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(invalid).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("rentAmount", "dueDay",
				"durationMonths", "adjustmentIndex", "startDate");

		MvcTestResult negative = createLease(ana, property, tenant, TERMS.replace("1500.00", "-1")
			.replace("\"dueDay\": 10", "\"dueDay\": 0")
			.replace("\"durationMonths\": 30", "\"durationMonths\": 0"));
		assertThat(negative).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(negative).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("rentAmount", "dueDay",
				"durationMonths");

		assertThat(createLease(ana, property, tenant, TERMS.replace("2027-01-15", "2020-03-01")))
			.hasStatus(HttpStatus.CREATED);
	}

	@Test
	@DisplayName("CA-004.3: imóvel ou inquilino de outro locador responde 404 e nada é criado")
	void rejectsOtherOwnersPropertyOrTenant() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");
		long anaProperty = createProperty(ana);
		long anaTenant = createTenant(ana, "Carlos");
		long brunoProperty = createProperty(bruno);
		long brunoTenant = createTenant(bruno, "Diana");

		assertThat(createLease(bruno, anaProperty, brunoTenant, TERMS)).hasStatus(HttpStatus.NOT_FOUND)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("PROPERTY_NOT_FOUND");
		assertThat(createLease(bruno, brunoProperty, anaTenant, TERMS)).hasStatus(HttpStatus.NOT_FOUND)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("TENANT_NOT_FOUND");
		assertThat(ids(list(bruno, "ACTIVE"))).isEmpty();
	}

	@Test
	@DisplayName("CA-004.4: imóvel ou inquilino arquivado responde 400")
	void rejectsArchivedPropertyOrTenant() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = createProperty(ana);
		long tenant = createTenant(ana, "Carlos");
		long archivedProperty = createProperty(ana);
		long archivedTenant = createTenant(ana, "Ex-inquilino");
		assertThat(post(ana, "/api/v1/properties/" + archivedProperty + "/archive", null)).hasStatusOk();
		assertThat(post(ana, "/api/v1/tenants/" + archivedTenant + "/archive", null)).hasStatusOk();

		assertThat(createLease(ana, archivedProperty, tenant, TERMS)).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("PROPERTY_ARCHIVED");
		assertThat(createLease(ana, property, archivedTenant, TERMS)).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("TENANT_ARCHIVED");
	}

	@Test
	@DisplayName("CA-004.5: contrato de outro locador não é visto, editado nem encerrado")
	void ownersNeverSeeOrChangeEachOthersLeases() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		MockHttpSession bruno = TestOwners.signup(mvc, "Bruno");
		long lease = idOf(createLease(ana, createProperty(ana), createTenant(ana, "Carlos"), TERMS));

		assertThat(mvc.get().uri("/api/v1/leases/{id}", lease).session(bruno)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(update(bruno, lease, TERMS)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(end(bruno, lease, "2027-06-30")).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(ids(list(bruno, "ACTIVE"))).isEmpty();
		assertThat(ids(list(bruno, "ENDED"))).isEmpty();

		assertThat(mvc.get().uri("/api/v1/leases/{id}", lease).session(ana)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("CA-004.7: edita os termos de um contrato ativo sem trocar imóvel nem inquilino")
	void updatesTerms() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = createProperty(ana);
		long tenant = createTenant(ana, "Carlos");
		long otherTenant = createTenant(ana, "Diana");
		long lease = idOf(createLease(ana, property, tenant, TERMS));

		MvcTestResult updated = update(ana, lease, """
				{"tenantId": %d, "rentAmount": 1650.50, "dueDay": 31, "startDate": "2027-02-01",
				 "durationMonths": 12, "adjustmentIndex": "IGPM", "lateFeePct": 2, "monthlyInterestPct": 0.5}
				""".formatted(otherTenant));

		assertThat(updated).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.rentAmount").isEqualTo(1650.5);
			assertThat(json).extractingPath("$.dueDay").isEqualTo(31);
			assertThat(json).extractingPath("$.startDate").isEqualTo("2027-02-01");
			assertThat(json).extractingPath("$.durationMonths").isEqualTo(12);
			assertThat(json).extractingPath("$.endDate").isEqualTo("2028-01-31");
			assertThat(json).extractingPath("$.adjustmentIndex").isEqualTo("IGPM");
			assertThat(json).extractingPath("$.lateFeePct").isEqualTo(2.0);
			assertThat(json).extractingPath("$.monthlyInterestPct").isEqualTo(0.5);
			assertThat(json).extractingPath("$.property.id").isEqualTo((int) property);
			assertThat(json).extractingPath("$.tenant.id").isEqualTo((int) tenant);
		});
	}

	@Test
	@DisplayName("CA-004.8: encerra o contrato, que muda de lista e não aceita mais edição")
	void endsLease() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long lease = idOf(createLease(ana, createProperty(ana), createTenant(ana, "Carlos"), TERMS));

		assertThat(end(ana, lease, "2027-01-14")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(end(ana, lease, null)).hasStatus(HttpStatus.BAD_REQUEST);

		assertThat(end(ana, lease, "2027-06-30")).hasStatusOk().bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.status").isEqualTo("ENDED");
			assertThat(json).extractingPath("$.endedOn").isEqualTo("2027-06-30");
		});
		assertThat(ids(list(ana, "ACTIVE"))).isEmpty();
		assertThat(ids(list(ana, "ENDED"))).containsExactly(lease);

		assertThat(update(ana, lease, "{" + TERMS + "}")).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("LEASE_ENDED");
		assertThat(end(ana, lease, "2027-07-31")).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("LEASE_ENDED");
	}

	@Test
	@DisplayName("CA-004.9: multa e juros aceitam vazio, 0 e até 100 com 2 casas")
	void validatesLateFeeAndInterest() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long tenant = createTenant(ana, "Carlos");
		String base = """
				"rentAmount": 1500, "dueDay": 10, "startDate": "2027-01-15", "durationMonths": 30,
				"adjustmentIndex": "NONE"
				""";

		MvcTestResult empty = createLease(ana, createProperty(ana), tenant, base);
		assertThat(empty).hasStatus(HttpStatus.CREATED).bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.lateFeePct").isNull();
			assertThat(json).extractingPath("$.monthlyInterestPct").isNull();
		});
		assertThat(createLease(ana, createProperty(ana), tenant,
				base + ", \"lateFeePct\": 0, \"monthlyInterestPct\": 100"))
			.hasStatus(HttpStatus.CREATED);
		assertThat(createLease(ana, createProperty(ana), tenant,
				base + ", \"lateFeePct\": 99.99, \"monthlyInterestPct\": 0.33"))
			.hasStatus(HttpStatus.CREATED);

		MvcTestResult invalid = createLease(ana, createProperty(ana), tenant,
				base + ", \"lateFeePct\": -1, \"monthlyInterestPct\": 100.01");
		assertThat(invalid).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(invalid).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("lateFeePct",
				"monthlyInterestPct");
		assertThat(createLease(ana, createProperty(ana), tenant, base + ", \"lateFeePct\": 2.555"))
			.hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors")
			.asMap()
			.containsOnlyKeys("lateFeePct");
	}

	@Test
	@DisplayName("CA-004.10: um contrato ativo por imóvel; depois de encerrar, aceita outro")
	void onlyOneActiveLeasePerProperty() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = createProperty(ana);
		long first = idOf(createLease(ana, property, createTenant(ana, "Carlos"), TERMS));
		long nextTenant = createTenant(ana, "Diana");

		assertThat(createLease(ana, property, nextTenant, TERMS)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("PROPERTY_HAS_ACTIVE_LEASE");

		assertThat(end(ana, first, "2027-06-30")).hasStatusOk();
		assertThat(createLease(ana, property, nextTenant, TERMS.replace("2027-01-15", "2027-07-01")))
			.hasStatus(HttpStatus.CREATED);
	}

	@Test
	@DisplayName("CA-004.11: imóvel ou inquilino com contrato ativo não pode ser arquivado")
	void cannotArchiveWithActiveLease() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long property = createProperty(ana);
		long tenant = createTenant(ana, "Carlos");
		long lease = idOf(createLease(ana, property, tenant, TERMS));

		assertThat(post(ana, "/api/v1/properties/" + property + "/archive", null)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("HAS_ACTIVE_LEASE");
		assertThat(post(ana, "/api/v1/tenants/" + tenant + "/archive", null)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.code")
			.isEqualTo("HAS_ACTIVE_LEASE");

		assertThat(end(ana, lease, "2027-06-30")).hasStatusOk();
		assertThat(post(ana, "/api/v1/properties/" + property + "/archive", null)).hasStatusOk();
		assertThat(post(ana, "/api/v1/tenants/" + tenant + "/archive", null)).hasStatusOk();
	}

	@Test
	@DisplayName("CA-004.12: sem sessão, as rotas de contrato respondem 401")
	void requiresAuthentication() {
		assertThat(mvc.get().uri("/api/v1/leases")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.get().uri("/api/v1/leases/1")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.post()
			.uri("/api/v1/leases")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{}")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.put()
			.uri("/api/v1/leases/1")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{}")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.post()
			.uri("/api/v1/leases/1/end")
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{}")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("CA-004.18: condomínio e IPTU na cobrança são false por padrão e salvos quando marcados")
	void chargeCondoAndIptuFlags() {
		MockHttpSession ana = TestOwners.signup(mvc, "Ana");
		long tenant = createTenant(ana, "Carlos");

		MvcTestResult unset = createLease(ana, createProperty(ana), tenant, TERMS);
		assertThat(unset).bodyJson().satisfies(json -> {
			assertThat(json).extractingPath("$.chargeCondo").isEqualTo(false);
			assertThat(json).extractingPath("$.chargeIptu").isEqualTo(false);
		});

		long lease = idOf(
				createLease(ana, createProperty(ana), tenant, TERMS + ", \"chargeCondo\": true, \"chargeIptu\": true"));
		Map<String, Object> row = jdbc.queryForMap("select charge_condo, charge_iptu from leases where id = ?", lease);
		assertThat(row).containsEntry("charge_condo", true).containsEntry("charge_iptu", true);

		assertThat(update(ana, lease, "{" + TERMS + ", \"chargeCondo\": false, \"chargeIptu\": true}")).hasStatusOk()
			.bodyJson()
			.satisfies(json -> {
				assertThat(json).extractingPath("$.chargeCondo").isEqualTo(false);
				assertThat(json).extractingPath("$.chargeIptu").isEqualTo(true);
			});
	}

	private long createProperty(MockHttpSession session) {
		return idOf(post(session, "/api/v1/properties", """
				{"nickname": "Apto Centro", "type": "APARTMENT", "street": "Rua das Flores", "number": "120",
				 "city": "Campinas", "state": "SP", "iptuAmount": 85.50, "condoAmount": 420.00}
				"""));
	}

	private long createTenant(MockHttpSession session, String name) {
		return idOf(post(session, "/api/v1/tenants", "{\"name\": \"%s\"}".formatted(name)));
	}

	private MvcTestResult createLease(MockHttpSession session, long propertyId, long tenantId, String fields) {
		return post(session, "/api/v1/leases",
				"{\"propertyId\": %d, \"tenantId\": %d, %s}".formatted(propertyId, tenantId, fields));
	}

	private MvcTestResult update(MockHttpSession session, long id, String json) {
		String body = json.strip().startsWith("{") ? json : "{" + json + "}";
		return mvc.put()
			.uri("/api/v1/leases/{id}", id)
			.session(session)
			.with(RealCsrf.token(mvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body)
			.exchange();
	}

	private MvcTestResult end(MockHttpSession session, long id, String endedOn) {
		String body = endedOn == null ? "{}" : "{\"endedOn\": \"%s\"}".formatted(endedOn);
		return post(session, "/api/v1/leases/" + id + "/end", body);
	}

	private MvcTestResult list(MockHttpSession session, String status) {
		return mvc.get().uri("/api/v1/leases?status={s}", status).session(session).exchange();
	}

	private MvcTestResult post(MockHttpSession session, String uri, String json) {
		var request = mvc.post().uri(uri).session(session).with(RealCsrf.token(mvc));
		if (json != null) {
			request = request.contentType(MediaType.APPLICATION_JSON).content(json);
		}
		return request.exchange();
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatus(HttpStatus.CREATED);
		return ((Number) JsonPath.read(contentOf(result), "$.id")).longValue();
	}

	private static List<Long> ids(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		List<Map<String, Object>> items = JsonPath.read(contentOf(result), "$");
		return items.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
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
