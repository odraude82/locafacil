package br.com.locafacil.charge;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.charge.ChargeSchedule.Period;
import br.com.locafacil.lease.Lease;
import br.com.locafacil.lease.LeaseEvents;
import br.com.locafacil.lease.LeaseRepository;
import br.com.locafacil.lease.LeaseStatus;
import br.com.locafacil.property.PropertyUpdated;
import br.com.locafacil.shared.BusinessException;

@Service
public class ChargeService {

	private final ChargeRepository charges;

	private final LeaseRepository leases;

	private final Clock clock;

	ChargeService(ChargeRepository charges, LeaseRepository leases, Clock clock) {
		this.charges = charges;
		this.leases = leases;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<ChargeResponse> listForLease(long ownerId, long leaseId) {
		// Contrato de outro locador: 404, como se não existisse (R-005.12).
		leases.findByIdAndOwnerId(leaseId, ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "LEASE_NOT_FOUND",
					"Contrato não encontrado."));
		LocalDate today = LocalDate.now(clock);
		return charges.findAllByLeaseIdOrderByDueDateAscIdAsc(leaseId)
			.stream()
			.map(c -> ChargeResponse.from(c, today))
			.toList();
	}

	/** Valor da parcela com multa e juros se paga em {@code date}, padrão hoje (R-007.5). */
	@Transactional(readOnly = true)
	public AmountDue amountDue(long ownerId, long chargeId, @Nullable LocalDate date) {
		Charge charge = loadPending(ownerId, chargeId);
		Lease lease = leases.findByIdAndOwnerId(charge.getLeaseId(), ownerId).orElseThrow();
		return AmountDue.of(charge.getAmount(), charge.getDueDate(), date == null ? LocalDate.now(clock) : date,
				lease.getLateFeePct(), lease.getMonthlyInterestPct());
	}

	/** Baixa manual: qualquer valor recebido marca a parcela como paga (R-007.1 a R-007.4). */
	@Transactional
	public ChargeResponse pay(long ownerId, long chargeId, PaymentRequest payment) {
		Charge charge = loadPending(ownerId, chargeId);
		charge.pay(payment.paidAt(), payment.paidAmount());
		return ChargeResponse.from(charge, LocalDate.now(clock));
	}

	/** Volta a parcela paga para em aberto, com o mesmo valor e vencimento (R-007.6). */
	@Transactional
	public ChargeResponse undoPayment(long ownerId, long chargeId) {
		Charge charge = load(ownerId, chargeId);
		if (charge.getStatus() != ChargeStatus.PAID) {
			throw new BusinessException(HttpStatus.CONFLICT, "CHARGE_NOT_PAID", "Esta parcela não está paga.");
		}
		charge.undoPayment();
		return ChargeResponse.from(charge, LocalDate.now(clock));
	}

	private Charge load(long ownerId, long chargeId) {
		// Parcela de outro locador: 404, como se não existisse (R-007.8).
		return charges.findByIdAndOwnerId(chargeId, ownerId)
			.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CHARGE_NOT_FOUND",
					"Parcela não encontrada."));
	}

	private Charge loadPending(long ownerId, long chargeId) {
		Charge charge = load(ownerId, chargeId);
		if (charge.getStatus() != ChargeStatus.PENDING) {
			throw new BusinessException(HttpStatus.CONFLICT, "CHARGE_NOT_PENDING", "Esta parcela não está em aberto.");
		}
		return charge;
	}

	/**
	 * Deixa as parcelas do contrato de acordo com os termos atuais (idempotente):
	 * <ul>
	 * <li>pendentes que vencem a partir de hoje são recalculadas, ou canceladas se o período deixou de
	 * existir (R-005.8, R-005.9);</li>
	 * <li>as que faltam na janela de 12 meses são criadas (R-005.5, R-005.6).</li>
	 * </ul>
	 * Pagas e em atraso não mudam. Contrato encerrado não gera parcelas.
	 */
	@Transactional
	public void sync(long leaseId) {
		Lease lease = leases.findById(leaseId).orElseThrow();
		if (lease.getStatus() != LeaseStatus.ACTIVE) {
			return;
		}
		LocalDate today = LocalDate.now(clock);
		var property = lease.getProperty();
		var amounts = ChargeSchedule.amounts(lease.getRentAmount(), property.getCondoAmount(),
				property.getIptuAmount(), lease.isChargeCondo(), lease.isChargeIptu());
		List<Period> schedule = ChargeSchedule.periods(lease.getStartDate(), lease.getDurationMonths(),
				lease.getDueDay());
		Map<LocalDate, Period> periodByMonth = schedule.stream()
			.collect(Collectors.toMap(Period::referenceMonth, Function.identity()));
		Map<LocalDate, Charge> existing = new HashMap<>();
		charges.findAllByLeaseIdOrderByDueDateAscIdAsc(leaseId).forEach(c -> existing.put(c.getReferenceMonth(), c));

		for (Charge charge : existing.values()) {
			if (charge.getStatus() == ChargeStatus.PENDING && !charge.getDueDate().isBefore(today)) {
				Period period = periodByMonth.get(charge.getReferenceMonth());
				if (period == null) {
					charge.cancel();
				}
				else {
					charge.schedule(period, amounts);
				}
			}
		}

		for (Period period : ChargeSchedule.inWindow(schedule, today)) {
			Charge charge = existing.get(period.referenceMonth());
			if (charge == null) {
				charge = new Charge(lease.getOwnerId(), lease.getId(), period.referenceMonth(), clock.instant());
				charge.schedule(period, amounts);
				charges.save(charge);
			}
			else if (charge.getStatus() == ChargeStatus.CANCELED) {
				charge.schedule(period, amounts);
			}
		}
	}

	@EventListener
	void onLeaseSaved(LeaseEvents.LeaseSaved event) {
		sync(event.leaseId());
	}

	/** Cancela as parcelas cujo período começa depois do encerramento (R-005.10). */
	@EventListener
	@Transactional
	void onLeaseEnded(LeaseEvents.LeaseEnded event) {
		Lease lease = leases.findById(event.leaseId()).orElseThrow();
		LocalDate endedOn = lease.getEndedOn();
		charges.findAllByLeaseIdOrderByDueDateAscIdAsc(lease.getId())
			.stream()
			.filter(c -> c.getStatus() == ChargeStatus.PENDING && c.getPeriodStart().isAfter(endedOn))
			.forEach(Charge::cancel);
	}

	/** Condomínio e IPTU do imóvel entram nas parcelas futuras do contrato ativo (R-005.9). */
	@EventListener
	void onPropertyUpdated(PropertyUpdated event) {
		leases.findByPropertyIdAndStatus(event.propertyId(), LeaseStatus.ACTIVE).ifPresent(l -> sync(l.getId()));
	}

}
