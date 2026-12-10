package br.com.locafacil.lease;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import br.com.locafacil.document.Document;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public final class LeaseDtos {

	private LeaseDtos() {
	}

	/** Grupo de validação só da criação: imóvel e inquilino não mudam depois (R-004.3). */
	public interface OnCreate {

	}

	/**
	 * Termos do contrato. Na edição, {@code propertyId} e {@code tenantId} são ignorados.
	 */
	public record LeaseRequest(@NotNull(groups = OnCreate.class, message = "Escolha o imóvel.") @Nullable Long propertyId,
			@NotNull(groups = OnCreate.class, message = "Escolha o inquilino.") @Nullable Long tenantId,
			@NotNull(message = "Informe o valor do aluguel.") @Positive(
					message = "Informe um valor maior que zero.") @Digits(integer = 10, fraction = 2,
							message = "Use no máximo 2 casas decimais.") BigDecimal rentAmount,
			@NotNull(message = "Informe o dia do vencimento.") @Min(value = 1,
					message = "Use um dia de 1 a 31.") @Max(value = 31, message = "Use um dia de 1 a 31.") Integer dueDay,
			@NotNull(message = "Informe a data de início.") LocalDate startDate,
			@NotNull(message = "Informe o prazo.") @Min(value = 1, message = "Use de 1 a 120 meses.") @Max(value = 120,
					message = "Use de 1 a 120 meses.") Integer durationMonths,
			@NotNull(message = "Escolha o índice de reajuste.") AdjustmentIndex adjustmentIndex,
			@Nullable @DecimalMin(value = "0", message = "Use de 0 a 100.") @DecimalMax(value = "100",
					message = "Use de 0 a 100.") @Digits(integer = 3, fraction = 2,
							message = "Use no máximo 2 casas decimais.") BigDecimal lateFeePct,
			@Nullable @DecimalMin(value = "0", message = "Use de 0 a 100.") @DecimalMax(value = "100",
					message = "Use de 0 a 100.") @Digits(integer = 3, fraction = 2,
							message = "Use no máximo 2 casas decimais.") BigDecimal monthlyInterestPct,
			// Ausente = false (R-004.13). Boolean, porque o Jackson 3 recusa primitivo ausente.
			@Nullable Boolean chargeCondo, @Nullable Boolean chargeIptu) {
	}

	public record EndLeaseRequest(@NotNull(message = "Informe a data de encerramento.") LocalDate endedOn) {
	}

	public record PropertySummary(long id, String title) {
	}

	public record TenantSummary(long id, String name) {
	}

	/** Só os metadados do PDF; o conteúdo vem pela rota do documento (spec 004b). */
	public record DocumentSummary(String filename, int sizeBytes, Instant uploadedAt) {

		static @Nullable DocumentSummary from(@Nullable Document d) {
			return d == null ? null : new DocumentSummary(d.getFilename(), d.getSizeBytes(), d.getCreatedAt());
		}

	}

	public record LeaseResponse(long id, PropertySummary property, TenantSummary tenant, BigDecimal rentAmount,
			int dueDay, LocalDate startDate, int durationMonths, LocalDate endDate, AdjustmentIndex adjustmentIndex,
			@Nullable BigDecimal lateFeePct, @Nullable BigDecimal monthlyInterestPct, boolean chargeCondo,
			boolean chargeIptu, LeaseStatus status, @Nullable LocalDate endedOn, @Nullable DocumentSummary document) {

		static LeaseResponse from(Lease l) {
			return new LeaseResponse(l.getId(), new PropertySummary(l.getProperty().getId(), l.getProperty().getTitle()),
					new TenantSummary(l.getTenant().getId(), l.getTenant().getName()), l.getRentAmount(),
					l.getDueDay(), l.getStartDate(), l.getDurationMonths(), l.getEndDate(), l.getAdjustmentIndex(),
					l.getLateFeePct(), l.getMonthlyInterestPct(), l.isChargeCondo(), l.isChargeIptu(),
					l.getStatus(), l.getEndedOn(), DocumentSummary.from(l.getDocument()));
		}

	}

}
