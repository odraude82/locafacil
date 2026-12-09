package br.com.locafacil.charge;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.jspecify.annotations.Nullable;

/**
 * Quanto a parcela vale se paga em {@code date}: multa única e juros simples pro rata dia sobre o valor
 * da parcela, com os percentuais do contrato (R-007.5). Só para sugestão e exibição; nada é gravado.
 */
public record AmountDue(LocalDate date, long daysLate, BigDecimal amount, BigDecimal lateFee, BigDecimal interest,
		BigDecimal total) {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private static final BigDecimal DAYS_IN_MONTH = BigDecimal.valueOf(30);

	public static AmountDue of(BigDecimal amount, LocalDate dueDate, LocalDate date, @Nullable BigDecimal lateFeePct,
			@Nullable BigDecimal monthlyInterestPct) {
		// Dias corridos, sem prorrogar vencimento em fim de semana ou feriado (decisão 5).
		long daysLate = Math.max(0, ChronoUnit.DAYS.between(dueDate, date));
		BigDecimal lateFee = BigDecimal.ZERO.setScale(2);
		BigDecimal interest = BigDecimal.ZERO.setScale(2);
		if (daysLate > 0) {
			lateFee = amount.multiply(orZero(lateFeePct)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
			interest = amount.multiply(orZero(monthlyInterestPct))
				.multiply(BigDecimal.valueOf(daysLate))
				.divide(HUNDRED.multiply(DAYS_IN_MONTH), 2, RoundingMode.HALF_UP);
		}
		return new AmountDue(date, daysLate, amount, lateFee, interest, amount.add(lateFee).add(interest));
	}

	private static BigDecimal orZero(@Nullable BigDecimal value) {
		return value == null ? BigDecimal.ZERO : value;
	}

}
