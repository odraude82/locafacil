package br.com.locafacil.lease;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import br.com.locafacil.document.Document;
import br.com.locafacil.property.Property;
import br.com.locafacil.tenant.Tenant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "leases")
public class Lease {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "owner_id", nullable = false, updatable = false)
	private Long ownerId;

	/** Imóvel e inquilino não mudam depois de criado o contrato (R-004.3). */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "property_id", nullable = false, updatable = false)
	private Property property;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "tenant_id", nullable = false, updatable = false)
	private Tenant tenant;

	@Column(name = "rent_amount", nullable = false, precision = 12, scale = 2)
	private BigDecimal rentAmount;

	@Column(name = "due_day", nullable = false)
	private short dueDay;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(name = "duration_months", nullable = false)
	private short durationMonths;

	@Enumerated(EnumType.STRING)
	@Column(name = "adjustment_index", nullable = false, length = 10)
	private AdjustmentIndex adjustmentIndex;

	@Column(name = "late_fee_pct", precision = 5, scale = 2)
	private @Nullable BigDecimal lateFeePct;

	@Column(name = "monthly_interest_pct", precision = 5, scale = 2)
	private @Nullable BigDecimal monthlyInterestPct;

	@Column(name = "charge_condo", nullable = false)
	private boolean chargeCondo;

	@Column(name = "charge_iptu", nullable = false)
	private boolean chargeIptu;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private LeaseStatus status = LeaseStatus.ACTIVE;

	@Column(name = "ended_on")
	private @Nullable LocalDate endedOn;

	/** PDF do contrato, opcional (spec 004b). */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "document_id")
	private @Nullable Document document;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Lease() {
	}

	Lease(Long ownerId, Property property, Tenant tenant, Instant createdAt) {
		this.ownerId = ownerId;
		this.property = property;
		this.tenant = tenant;
		this.createdAt = createdAt;
	}

	void update(LeaseDtos.LeaseRequest r) {
		this.rentAmount = twoDecimals(r.rentAmount());
		this.dueDay = r.dueDay().shortValue();
		this.startDate = r.startDate();
		this.durationMonths = r.durationMonths().shortValue();
		this.adjustmentIndex = r.adjustmentIndex();
		this.lateFeePct = r.lateFeePct() == null ? null : twoDecimals(r.lateFeePct());
		this.monthlyInterestPct = r.monthlyInterestPct() == null ? null : twoDecimals(r.monthlyInterestPct());
		this.chargeCondo = Boolean.TRUE.equals(r.chargeCondo());
		this.chargeIptu = Boolean.TRUE.equals(r.chargeIptu());
	}

	/** Mesma escala do banco (numeric(…,2)); a validação já garante no máximo 2 casas. */
	private static BigDecimal twoDecimals(BigDecimal value) {
		return value.setScale(2, RoundingMode.UNNECESSARY);
	}

	void end(LocalDate endedOn) {
		this.status = LeaseStatus.ENDED;
		this.endedOn = endedOn;
	}

	/** Troca o PDF (ou tira, com null) e devolve o anterior, para ser apagado (R-004b.5). */
	@Nullable Document replaceDocument(@Nullable Document document) {
		Document previous = this.document;
		this.document = document;
		return previous;
	}

	public LocalDate getEndDate() {
		return LeaseTerms.endDate(startDate, durationMonths);
	}

	public Long getId() {
		return id;
	}

	public Long getOwnerId() {
		return ownerId;
	}

	public Property getProperty() {
		return property;
	}

	public Tenant getTenant() {
		return tenant;
	}

	public BigDecimal getRentAmount() {
		return rentAmount;
	}

	public int getDueDay() {
		return dueDay;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public int getDurationMonths() {
		return durationMonths;
	}

	public AdjustmentIndex getAdjustmentIndex() {
		return adjustmentIndex;
	}

	public @Nullable BigDecimal getLateFeePct() {
		return lateFeePct;
	}

	public @Nullable BigDecimal getMonthlyInterestPct() {
		return monthlyInterestPct;
	}

	public boolean isChargeCondo() {
		return chargeCondo;
	}

	public boolean isChargeIptu() {
		return chargeIptu;
	}

	public LeaseStatus getStatus() {
		return status;
	}

	public @Nullable LocalDate getEndedOn() {
		return endedOn;
	}

	public @Nullable Document getDocument() {
		return document;
	}

}
