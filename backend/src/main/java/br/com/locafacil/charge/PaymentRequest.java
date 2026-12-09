package br.com.locafacil.charge;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

/** Baixa manual (R-007.2 a R-007.4). "Hoje" vem do {@code Clock} da aplicação (ver {@code TimeConfig}). */
public record PaymentRequest(
		@NotNull(message = "Informe a data do pagamento.") @PastOrPresent(
				message = "A data do pagamento não pode ser futura.") LocalDate paidAt,
		@NotNull(message = "Informe o valor recebido.") @Positive(
				message = "Informe um valor maior que zero.") @Digits(integer = 10, fraction = 2,
						message = "Use no máximo 2 casas decimais.") BigDecimal paidAmount) {
}
