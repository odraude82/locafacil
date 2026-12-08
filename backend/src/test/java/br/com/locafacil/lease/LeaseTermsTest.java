package br.com.locafacil.lease;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("spec-004")
class LeaseTermsTest {

	@Test
	@DisplayName("CA-004.6: término é início + prazo em meses − 1 dia")
	void endDateIsStartPlusMonthsMinusOneDay() {
		assertThat(LeaseTerms.endDate(LocalDate.of(2027, 1, 15), 30)).isEqualTo(LocalDate.of(2029, 7, 14));
		assertThat(LeaseTerms.endDate(LocalDate.of(2027, 1, 31), 1)).isEqualTo(LocalDate.of(2027, 2, 27));
		assertThat(LeaseTerms.endDate(LocalDate.of(2027, 3, 1), 12)).isEqualTo(LocalDate.of(2028, 2, 29));
	}

}
