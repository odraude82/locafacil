package br.com.locafacil.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CpfTest {

	@Test
	void masksAllButTheMiddleSixDigits() {
		assertThat(Cpf.mask("52998224725")).isEqualTo("***.982.247-**");
	}

	@Test
	void normalizesValidCpfAndRejectsInvalid() {
		assertThat(Cpf.normalize(" 529.982.247-25 ")).contains("52998224725");
		assertThat(Cpf.normalize("529.982.247-24")).isEmpty();
		assertThat(Cpf.normalize("000.000.000-00")).isEmpty();
	}

}
