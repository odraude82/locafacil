package br.com.locafacil.owner;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PixKeysTest {

	@ParameterizedTest
	@CsvSource({ "529.982.247-25, 52998224725", "52998224725, 52998224725", "' 529 982 247 25 ', 52998224725" })
	void acceptsValidCpfAndStripsPunctuation(String raw, String expected) {
		assertThat(PixKeys.normalize(PixKeyType.CPF, raw)).contains(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "529.982.247-24", "111.111.111-11", "1234567890", "abc" })
	void rejectsInvalidCpf(String raw) {
		assertThat(PixKeys.normalize(PixKeyType.CPF, raw)).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({ "11.222.333/0001-81, 11222333000181", "12.ABC.345/01DE-35, 12ABC34501DE35",
			"12.abc.345/01de-35, 12ABC34501DE35" })
	void acceptsNumericAndAlphanumericCnpj(String raw, String expected) {
		assertThat(PixKeys.normalize(PixKeyType.CNPJ, raw)).contains(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "11.222.333/0001-82", "00.000.000/0000-00", "12.ABC.345/01DE-36" })
	void rejectsInvalidCnpj(String raw) {
		assertThat(PixKeys.normalize(PixKeyType.CNPJ, raw)).isEmpty();
	}

	@Test
	void normalizesEmailToLowercase() {
		assertThat(PixKeys.normalize(PixKeyType.EMAIL, " Ana.Silva@Exemplo.com.br ")).contains("ana.silva@exemplo.com.br");
		assertThat(PixKeys.normalize(PixKeyType.EMAIL, "sem-arroba.com")).isEmpty();
		assertThat(PixKeys.normalize(PixKeyType.EMAIL, "a".repeat(70) + "@ex.com.br")).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({ "'(11) 98765-4321', +5511987654321", "+55 11 98765-4321, +5511987654321",
			"'(11) 3456-7890', +551134567890" })
	void normalizesPhoneToInternationalFormat(String raw, String expected) {
		assertThat(PixKeys.normalize(PixKeyType.PHONE, raw)).contains(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "98765-4321", "+1 415 555 0100 00", "(01) 98765-4321" })
	void rejectsInvalidPhone(String raw) {
		assertThat(PixKeys.normalize(PixKeyType.PHONE, raw)).isEmpty();
	}

	@Test
	void acceptsRandomKeyInUuidFormat() {
		assertThat(PixKeys.normalize(PixKeyType.RANDOM, "123E4567-E89B-12D3-A456-426614174000"))
			.contains("123e4567-e89b-12d3-a456-426614174000");
		assertThat(PixKeys.normalize(PixKeyType.RANDOM, "123e4567e89b12d3a456426614174000")).isEmpty();
	}

}
