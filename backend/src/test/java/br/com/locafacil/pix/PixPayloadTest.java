package br.com.locafacil.pix;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("spec-006")
class PixPayloadTest {

	/** Manual de Padrões para Iniciação do Pix (Banco Central), seção 2.6.3. */
	private static final String BCB_STATIC_EXAMPLE = "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-"
			+ "4266554400005204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D";

	@Test
	@DisplayName("CA-006.1: reproduz byte a byte o exemplo de QR Code estático do manual do Banco Central")
	void matchesCentralBankExample() {
		String payload = new PixPayload("123e4567-e12b-12d1-a456-426655440000", "Fulano de Tal", "BRASILIA", null,
				null, null)
			.encode();

		assertThat(payload).isEqualTo(BCB_STATIC_EXAMPLE);
	}

	@Test
	@DisplayName("CA-006.2: CRC16-CCITT confere com o valor de verificação e com o código gerado")
	void crc16() {
		assertThat(PixPayload.crc16("123456789")).isEqualTo("29B1");

		String payload = new PixPayload("+5511987654321", "ANA SOUZA", "CAMPINAS", new BigDecimal("1920.00"),
				"LF1042", "Aluguel 01/2027")
			.encode();
		String body = payload.substring(0, payload.length() - 4);
		assertThat(body).endsWith("6304");
		assertThat(payload).endsWith(PixPayload.crc16(body));
	}

	@Test
	@DisplayName("CA-006.3: valor com ponto e 2 casas, e campo 54 com o tamanho certo")
	void amountFormat() {
		assertThat(encodeWithAmount("1920")).contains("54071920.00");
		assertThat(encodeWithAmount("0.5")).contains("54040.50");
		assertThat(encodeWithAmount("12345.67")).contains("540812345.67");
	}

	@Test
	@DisplayName("CA-006.4: nome e cidade sem acentos e caracteres especiais, cortados em 25 e 15")
	void normalizesNameAndCity() {
		assertThat(PixPayload.merchantName("José da Conceição")).isEqualTo("JOSE DA CONCEICAO");
		assertThat(PixPayload.merchantName("Maria Antônia Gonçalves de Albuquerque"))
			.isEqualTo("MARIA ANTONIA GONCALVES D")
			.hasSize(25);
		assertThat(PixPayload.merchantCity("São José dos Campos")).isEqualTo("SAO JOSE DOS CA").hasSize(15);
		assertThat(PixPayload.merchantCity("Santa Bárbara d'Oeste")).isEqualTo("SANTA BARBARA D");
		assertThat(PixPayload.merchantName("  Ana   O'Neil-Souza ")).isEqualTo("ANA ONEILSOUZA");
	}

	@Test
	@DisplayName("CA-006.5: cada tipo de chave vai no campo 26 como gravada; sem espaço, a descrição sai")
	void keysAndDescriptionLimit() {
		for (String key : new String[] { "52998224725", "12ABC34501DE35", "ana@exemplo.com", "+5511987654321",
				"123e4567-e12b-12d1-a456-426655440000" }) {
			String payload = new PixPayload(key, "ANA", "CAMPINAS", BigDecimal.TEN, "LF1", "Aluguel 01/2027").encode();
			String keyField = "01" + "%02d".formatted(key.length()) + key;
			assertThat(payload).contains("0014br.gov.bcb.pix" + keyField + "0215Aluguel 01/2027");
		}

		String longEmail = "a".repeat(65) + "@exemplo.com";
		assertThat(longEmail).hasSize(77);
		String payload = new PixPayload(longEmail, "ANA", "CAMPINAS", BigDecimal.TEN, "LF1", "Aluguel 01/2027")
			.encode();
		assertThat(payload).startsWith("00020126990014br.gov.bcb.pix0177" + longEmail + "52040000")
			.doesNotContain("Aluguel");
	}

	private static String encodeWithAmount(String amount) {
		return new PixPayload("ana@exemplo.com", "ANA", "CAMPINAS", new BigDecimal(amount), "LF1", null).encode();
	}

}
