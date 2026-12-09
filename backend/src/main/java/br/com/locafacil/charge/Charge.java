package br.com.locafacil.charge;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "charges")
public class Charge {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "owner_id", nullable = false, updatable = false)
	private Long ownerId;

	@Column(name = "lease_id", nullable = false, updatable = false)
	private Long leaseId;

	@Column(name = "reference_month", nullable = false, updatable = false)
	private LocalDate referenceMonth;

	@Column(name = "period_start", nullable = false)
	private LocalDate periodStart;

	@Column(name = "period_end", nullable = false)
	private LocalDate periodEnd;

	@Column(name = "due_date", nullable = false)
	private LocalDate dueDate;

	@Column(name = "rent_amount", nullable = false, precision = 12, scale = 2)
	private BigDecimal rentAmount;

	@Column(name = "condo_amount", nullable = false, precision = 12, scale = 2)
	private BigDecimal condoAmount;

	@Column(name = "iptu_amount", nullable = false, precision = 12, scale = 2)
	private BigDecimal iptuAmount;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ChargeStatus status = ChargeStatus.PENDING;

	@Column(name = "paid_at")
	private @Nullable LocalDate paidAt;

	@Column(name = "paid_amount", precision = 12, scale = 2)
	private @Nullable BigDecimal paidAmount;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Charge() {
	}

	Charge(Long ownerId, Long leaseId, LocalDate referenceMonth, Instant createdAt) {
		this.ownerId = ownerId;
		this.leaseId = leaseId;
		this.referenceMonth = referenceMonth;
		this.createdAt = createdAt;
	}

	/** Grava período, vencimento e valores; volta a PENDING (também reativa uma cancelada). */
	void schedule(ChargeSchedule.Period period, ChargeSchedule.Amounts amounts) {
		this.periodStart = period.start();
		this.periodEnd = period.end();
		this.dueDate = period.dueDate();
		this.rentAmount = amounts.rent();
		this.condoAmount = amounts.condo();
		this.iptuAmount = amounts.iptu();
		this.amount = amounts.total();
		this.status = ChargeStatus.PENDING;
	}

	void pay(LocalDate paidAt, BigDecimal paidAmount) {
		this.status = ChargeStatus.PAID;
		this.paidAt = paidAt;
		this.paidAmount = paidAmount;
	}

	void undoPayment() {
		this.status = ChargeStatus.PENDING;
		this.paidAt = null;
		this.paidAmount = null;
	}

	void cancel() {
		this.status = ChargeStatus.CANCELED;
	}

	public boolean isOverdue(LocalDate today) {
		return status == ChargeStatus.PENDING && dueDate.isBefore(today);
	}

	public Long getId() {
		return id;
	}

	public Long getOwnerId() {
		return ownerId;
	}

	public Long getLeaseId() {
		return leaseId;
	}

	public LocalDate getReferenceMonth() {
		return referenceMonth;
	}

	public LocalDate getPeriodStart() {
		return periodStart;
	}

	public LocalDate getPeriodEnd() {
		return periodEnd;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public BigDecimal getRentAmount() {
		return rentAmount;
	}

	public BigDecimal getCondoAmount() {
		return condoAmount;
	}

	public BigDecimal getIptuAmount() {
		return iptuAmount;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public ChargeStatus getStatus() {
		return status;
	}

	public @Nullable LocalDate getPaidAt() {
		return paidAt;
	}

	public @Nullable BigDecimal getPaidAmount() {
		return paidAmount;
	}

}
