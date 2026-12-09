package br.com.locafacil.charge;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Cálculo da agenda de parcelas (spec 005), sem banco: períodos, vencimentos, valores e a janela
 * de 12 meses.
 */
public final class ChargeSchedule {

	/** Meses de vencimentos mantidos gerados, contando o mês atual (R-005.5). */
	static final int WINDOW_MONTHS = 12;

	private ChargeSchedule() {
	}

	/**
	 * Um período de cobrança: competência (dia 1 do mês em que começa), início, fim e vencimento.
	 */
	public record Period(LocalDate referenceMonth, LocalDate start, LocalDate end, LocalDate dueDate) {
	}

	public record Amounts(BigDecimal rent, BigDecimal condo, BigDecimal iptu, BigDecimal total) {
	}

	/**
	 * Períodos do contrato (R-005.1): o período k vai de início + k meses até início + k+1 meses − 1
	 * dia; vence no dia do contrato do mês seguinte à competência (R-005.3).
	 */
	public static List<Period> periods(LocalDate leaseStart, int durationMonths, int dueDay) {
		var periods = new ArrayList<Period>(durationMonths);
		for (int k = 0; k < durationMonths; k++) {
			LocalDate start = leaseStart.plusMonths(k);
			LocalDate end = leaseStart.plusMonths(k + 1L).minusDays(1);
			YearMonth competence = YearMonth.from(start);
			periods.add(new Period(competence.atDay(1), start, end, dueDate(competence.plusMonths(1), dueDay)));
		}
		return periods;
	}

	/** Dia de vencimento no mês; se o dia não existir, o último dia do mês. */
	public static LocalDate dueDate(YearMonth month, int dueDay) {
		return month.atDay(Math.min(dueDay, month.lengthOfMonth()));
	}

	public static LocalDate windowStart(LocalDate today) {
		return today.withDayOfMonth(1);
	}

	public static LocalDate windowEnd(LocalDate today) {
		return YearMonth.from(today).plusMonths(WINDOW_MONTHS - 1L).atEndOfMonth();
	}

	/** Períodos cujo vencimento cai na janela (R-005.5 e R-005.6). */
	public static List<Period> inWindow(List<Period> periods, LocalDate today) {
		LocalDate from = windowStart(today);
		LocalDate to = windowEnd(today);
		return periods.stream().filter(p -> !p.dueDate().isBefore(from) && !p.dueDate().isAfter(to)).toList();
	}

	/** Aluguel + condomínio e IPTU marcados no contrato; valor vazio conta zero (R-005.4). */
	public static Amounts amounts(BigDecimal rent, @Nullable BigDecimal condo, @Nullable BigDecimal iptu,
			boolean chargeCondo, boolean chargeIptu) {
		BigDecimal r = money(rent);
		BigDecimal c = chargeCondo && condo != null ? money(condo) : money(BigDecimal.ZERO);
		BigDecimal i = chargeIptu && iptu != null ? money(iptu) : money(BigDecimal.ZERO);
		return new Amounts(r, c, i, r.add(c).add(i));
	}

	private static BigDecimal money(BigDecimal value) {
		return value.setScale(2, RoundingMode.UNNECESSARY);
	}

}
