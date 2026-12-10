package br.com.locafacil.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import br.com.locafacil.charge.ChargeStatus;

/** Painel da tela inicial (spec 008). */
public record DashboardResponse(LocalDate today, Received received, Overdue overdue, Upcoming upcoming) {

	/** Pagamentos com data no mês atual (R-008.3). */
	public record Received(LocalDate month, BigDecimal total, int count) {
	}

	/** Pendentes vencidas antes de hoje (R-008.4). */
	public record Overdue(BigDecimal total, int count, List<DashboardCharge> charges) {
	}

	/** Pendentes com vencimento de {@code from} a {@code to} (R-008.5). */
	public record Upcoming(LocalDate from, LocalDate to, List<DashboardCharge> charges) {
	}

	/**
	 * Campos da lista de parcelas do contrato, mais contrato, imóvel e inquilino (R-008.7); {@code daysLate} só
	 * nas em atraso.
	 */
	public record DashboardCharge(long id, long leaseId, String propertyLabel, String tenantName,
			LocalDate referenceMonth, LocalDate periodStart, LocalDate periodEnd, LocalDate dueDate,
			BigDecimal rentAmount, BigDecimal condoAmount, BigDecimal iptuAmount, BigDecimal amount,
			ChargeStatus status, boolean overdue, @Nullable Integer daysLate) {
	}

}
