package br.com.locafacil.charge;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import br.com.locafacil.charge.ChargeSchedule.Period;
import br.com.locafacil.lease.LeaseTerms;

@Tag("spec-005")
class ChargeScheduleTest {

	@Test
	@DisplayName("CA-005.1: um período por mês de contrato, acompanhando a data de início")
	void periodsFollowStartDate() {
		List<Period> periods = ChargeSchedule.periods(LocalDate.of(2027, 1, 15), 30, 10);

		assertThat(periods).hasSize(30);
		assertThat(periods.getFirst().start()).isEqualTo(LocalDate.of(2027, 1, 15));
		assertThat(periods.getFirst().end()).isEqualTo(LocalDate.of(2027, 2, 14));
		assertThat(periods.getFirst().referenceMonth()).isEqualTo(LocalDate.of(2027, 1, 1));
		assertThat(periods.getLast().start()).isEqualTo(LocalDate.of(2029, 6, 15));
		assertThat(periods.getLast().end()).isEqualTo(LocalDate.of(2029, 7, 14));
		assertThat(periods).extracting(Period::referenceMonth).doesNotHaveDuplicates();

		List<Period> fromEndOfMonth = ChargeSchedule.periods(LocalDate.of(2027, 1, 31), 3, 5);
		assertThat(fromEndOfMonth).extracting(Period::start)
			.containsExactly(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31));
		// O último período termina no término do contrato (R-004.6): 31/01 + 3 meses − 1 dia.
		assertThat(fromEndOfMonth.getLast().end()).isEqualTo(LocalDate.of(2027, 4, 29))
			.isEqualTo(LeaseTerms.endDate(LocalDate.of(2027, 1, 31), 3));
		assertThat(periods.getLast().end()).isEqualTo(LeaseTerms.endDate(LocalDate.of(2027, 1, 15), 30));
	}

	@Test
	@DisplayName("CA-005.2: vence no dia do contrato, no mês seguinte à competência; dia inexistente vira o último")
	void dueDateIsNextMonthClampedToLastDay() {
		assertThat(ChargeSchedule.periods(LocalDate.of(2027, 1, 15), 1, 10).getFirst().dueDate())
			.isEqualTo(LocalDate.of(2027, 2, 10));
		assertThat(ChargeSchedule.dueDate(YearMonth.of(2027, 2), 31)).isEqualTo(LocalDate.of(2027, 2, 28));
		assertThat(ChargeSchedule.dueDate(YearMonth.of(2028, 2), 31)).isEqualTo(LocalDate.of(2028, 2, 29));
		assertThat(ChargeSchedule.dueDate(YearMonth.of(2027, 4), 30)).isEqualTo(LocalDate.of(2027, 4, 30));
		assertThat(ChargeSchedule.dueDate(YearMonth.of(2027, 4), 31)).isEqualTo(LocalDate.of(2027, 4, 30));
	}

	@Test
	@DisplayName("CA-005.3: valor soma condomínio e IPTU só quando marcados; vazio conta zero")
	void amountAddsOnlyFlaggedComponents() {
		var rent = new BigDecimal("1500.00");
		var condo = new BigDecimal("420.00");
		var iptu = new BigDecimal("85.50");

		assertThat(ChargeSchedule.amounts(rent, condo, iptu, false, false).total()).isEqualByComparingTo("1500.00");
		assertThat(ChargeSchedule.amounts(rent, condo, iptu, true, false).total()).isEqualByComparingTo("1920.00");
		var all = ChargeSchedule.amounts(rent, condo, iptu, true, true);
		assertThat(all.total()).isEqualByComparingTo("2005.50");
		assertThat(all.condo()).isEqualByComparingTo("420.00");
		assertThat(all.iptu()).isEqualByComparingTo("85.50");
		var empty = ChargeSchedule.amounts(rent, null, null, true, true);
		assertThat(empty.total()).isEqualByComparingTo("1500.00");
		assertThat(empty.condo()).isEqualByComparingTo("0");
		assertThat(empty.total().scale()).isEqualTo(2);
	}

	@Test
	@DisplayName("CA-005.4: janela de 12 meses a partir do mês atual; nada vencido antes dele")
	void windowStartsAtCurrentMonth() {
		var today = LocalDate.of(2026, 12, 8);
		assertThat(ChargeSchedule.windowStart(today)).isEqualTo(LocalDate.of(2026, 12, 1));
		assertThat(ChargeSchedule.windowEnd(today)).isEqualTo(LocalDate.of(2027, 11, 30));

		List<Period> inWindow = ChargeSchedule.inWindow(ChargeSchedule.periods(LocalDate.of(2027, 1, 15), 30, 10),
				today);
		assertThat(inWindow).extracting(Period::dueDate)
			.hasSize(10)
			.startsWith(LocalDate.of(2027, 2, 10))
			.endsWith(LocalDate.of(2027, 11, 10));

		List<Period> ongoing = ChargeSchedule.inWindow(ChargeSchedule.periods(LocalDate.of(2025, 3, 1), 30, 5),
				today);
		assertThat(ongoing).extracting(Period::dueDate)
			.allSatisfy(due -> assertThat(due).isAfterOrEqualTo(LocalDate.of(2026, 12, 1)))
			.startsWith(LocalDate.of(2026, 12, 5))
			.hasSize(10);
	}

}
