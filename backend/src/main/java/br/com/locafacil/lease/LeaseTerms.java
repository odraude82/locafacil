package br.com.locafacil.lease;

import java.time.LocalDate;

/**
 * Regras de datas do contrato (spec 004).
 */
public final class LeaseTerms {

	private LeaseTerms() {
	}

	/**
	 * Último dia do contrato: início + prazo em meses − 1 dia (R-004.6). Quando o dia de início não
	 * existe no mês final, {@link LocalDate#plusMonths} usa o último dia do mês, como no vencimento.
	 */
	public static LocalDate endDate(LocalDate start, int durationMonths) {
		return start.plusMonths(durationMonths).minusDays(1);
	}

}
