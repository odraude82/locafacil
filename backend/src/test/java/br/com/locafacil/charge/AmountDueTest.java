package br.com.locafacil.charge;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("spec-007")
class AmountDueTest {

	private static final LocalDate DUE = LocalDate.of(2027, 2, 10);

	private static final BigDecimal AMOUNT = new BigDecimal("1920.00");

	@Test
	@DisplayName("CA-007.1: pagamento no vencimento ou antes não tem multa nem juros")
	void noFeesUntilDueDate() {
		for (LocalDate date : new LocalDate[] { DUE, DUE.minusDays(5) }) {
			AmountDue due = AmountDue.of(AMOUNT, DUE, date, new BigDecimal("10"), new BigDecimal("1"));

			assertThat(due.daysLate()).isZero();
			assertThat(due.lateFee()).isEqualByComparingTo("0");
			assertThat(due.interest()).isEqualByComparingTo("0");
			assertThat(due.total()).isEqualTo(new BigDecimal("1920.00"));
		}
	}

	@Test
	@DisplayName("CA-007.2: R$ 1.920,00 com 10% de multa e 1% ao mês, 15 dias de atraso, dá R$ 2.121,60")
	void exampleFromSpec() {
		AmountDue due = AmountDue.of(AMOUNT, DUE, LocalDate.of(2027, 2, 25), new BigDecimal("10.00"),
				new BigDecimal("1.00"));

		assertThat(due.date()).isEqualTo(LocalDate.of(2027, 2, 25));
		assertThat(due.daysLate()).isEqualTo(15);
		assertThat(due.amount()).isEqualTo(new BigDecimal("1920.00"));
		assertThat(due.lateFee()).isEqualTo(new BigDecimal("192.00"));
		assertThat(due.interest()).isEqualTo(new BigDecimal("9.60"));
		assertThat(due.total()).isEqualTo(new BigDecimal("2121.60"));
	}

	@Test
	@DisplayName("CA-007.3: contrato sem multa e sem juros cobra só o valor da parcela, mesmo em atraso")
	void noPercentagesNoFees() {
		AmountDue due = AmountDue.of(AMOUNT, DUE, LocalDate.of(2027, 3, 30), null, null);

		assertThat(due.daysLate()).isEqualTo(48);
		assertThat(due.lateFee()).isEqualByComparingTo("0");
		assertThat(due.interest()).isEqualByComparingTo("0");
		assertThat(due.total()).isEqualTo(new BigDecimal("1920.00"));
	}

	@Test
	@DisplayName("CA-007.4: juros arredondados para centavos, meio para cima")
	void roundsToCents() {
		BigDecimal thousand = new BigDecimal("1000.00");
		LocalDate oneDayLate = DUE.plusDays(1);

		assertThat(AmountDue.of(thousand, DUE, oneDayLate, null, new BigDecimal("1")).interest())
			.isEqualTo(new BigDecimal("0.33"));
		assertThat(AmountDue.of(thousand, DUE, oneDayLate, null, new BigDecimal("2")).interest())
			.isEqualTo(new BigDecimal("0.67"));
		assertThat(AmountDue.of(new BigDecimal("1234.56"), DUE, oneDayLate, new BigDecimal("2.5"), null).lateFee())
			.isEqualTo(new BigDecimal("30.86"));
	}

}
