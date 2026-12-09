package br.com.locafacil.charge;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

public record ChargeResponse(long id, LocalDate referenceMonth, LocalDate periodStart, LocalDate periodEnd,
		LocalDate dueDate, BigDecimal rentAmount, BigDecimal condoAmount, BigDecimal iptuAmount, BigDecimal amount,
		ChargeStatus status, boolean overdue, @Nullable LocalDate paidAt, @Nullable BigDecimal paidAmount) {

	static ChargeResponse from(Charge c, LocalDate today) {
		return new ChargeResponse(c.getId(), c.getReferenceMonth(), c.getPeriodStart(), c.getPeriodEnd(),
				c.getDueDate(), c.getRentAmount(), c.getCondoAmount(), c.getIptuAmount(), c.getAmount(),
				c.getStatus(), c.isOverdue(today), c.getPaidAt(), c.getPaidAmount());
	}

}
