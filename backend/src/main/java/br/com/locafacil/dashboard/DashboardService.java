package br.com.locafacil.dashboard;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.charge.Charge;
import br.com.locafacil.charge.ChargeRepository;
import br.com.locafacil.charge.ChargeStatus;
import br.com.locafacil.dashboard.DashboardResponse.DashboardCharge;
import br.com.locafacil.lease.Lease;
import br.com.locafacil.lease.LeaseRepository;

@Service
class DashboardService {

	/** Próximos vencimentos: hoje e os 29 dias seguintes (R-008.5). */
	static final int UPCOMING_DAYS = 30;

	private final ChargeRepository charges;

	private final LeaseRepository leases;

	private final Clock clock;

	DashboardService(ChargeRepository charges, LeaseRepository leases, Clock clock) {
		this.charges = charges;
		this.leases = leases;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	DashboardResponse dashboard(long ownerId) {
		LocalDate today = LocalDate.now(clock);
		LocalDate month = today.withDayOfMonth(1);
		LocalDate upcomingTo = today.plusDays(UPCOMING_DAYS - 1);

		List<Charge> paid = charges.findAllByOwnerIdAndStatusAndPaidAtBetween(ownerId, ChargeStatus.PAID, month,
				today.with(TemporalAdjusters.lastDayOfMonth()));
		List<Charge> overdue = charges.findAllByOwnerIdAndStatusAndDueDateBeforeOrderByDueDateAscIdAsc(ownerId,
				ChargeStatus.PENDING, today);
		List<Charge> upcoming = charges.findAllByOwnerIdAndStatusAndDueDateBetweenOrderByDueDateAscIdAsc(ownerId,
				ChargeStatus.PENDING, today, upcomingTo);

		Map<Long, Lease> leaseById = leases
			.findAllByOwnerIdAndIdIn(ownerId,
					Stream.concat(overdue.stream(), upcoming.stream()).map(Charge::getLeaseId).distinct().toList())
			.stream()
			.collect(Collectors.toMap(Lease::getId, Function.identity()));

		return new DashboardResponse(today,
				new DashboardResponse.Received(month, sum(paid.stream().map(Charge::getPaidAmount)), paid.size()),
				new DashboardResponse.Overdue(sum(overdue.stream().map(Charge::getAmount)), overdue.size(),
						overdue.stream().map(c -> item(c, leaseById, today)).toList()),
				new DashboardResponse.Upcoming(today, upcomingTo,
						upcoming.stream().map(c -> item(c, leaseById, today)).toList()));
	}

	private static DashboardCharge item(Charge c, Map<Long, Lease> leaseById, LocalDate today) {
		Lease lease = leaseById.get(c.getLeaseId());
		boolean overdue = c.isOverdue(today);
		return new DashboardCharge(c.getId(), c.getLeaseId(), lease.getProperty().getTitle(),
				lease.getTenant().getName(), c.getReferenceMonth(), c.getPeriodStart(), c.getPeriodEnd(),
				c.getDueDate(), c.getRentAmount(), c.getCondoAmount(), c.getIptuAmount(), c.getAmount(),
				c.getStatus(), overdue, overdue ? (int) ChronoUnit.DAYS.between(c.getDueDate(), today) : null);
	}

	private static BigDecimal sum(Stream<BigDecimal> amounts) {
		return amounts.reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
	}

}
