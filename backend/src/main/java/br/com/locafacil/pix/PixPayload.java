package br.com.locafacil.pix;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

/**
 * Código "copia e cola" do Pix estático (BR Code, padrão EMV), conforme o Manual de Padrões para
 * Iniciação do Pix do Banco Central (spec 006, R-006.1 a R-006.7). Contém a chave Pix: nunca logar.
 *
 * @param key chave Pix já normalizada
 * @param merchantName nome do recebedor, já tratado por {@link #merchantName(String)}
 * @param merchantCity cidade do recebedor, já tratada por {@link #merchantCity(String)}
 * @param amount valor; sem valor, o pagador digita
 * @param txid identificador (até 25 letras e dígitos); sem ele, "***"
 * @param description texto livre mostrado ao pagador; omitido se não couber no campo 26
 */
public record PixPayload(String key, String merchantName, String merchantCity, @Nullable BigDecimal amount,
		@Nullable String txid, @Nullable String description) {

	private static final String GUI = "br.gov.bcb.pix";

	private static final int MAX_FIELD = 99;

	public String encode() {
		String account = field("00", GUI) + field("01", key);
		if (description != null && !description.isBlank()) {
			// Chave e descrição dividem os 99 caracteres do campo 26 (manual, seção 2.6.1).
			String withDescription = account + field("02", description);
			if (withDescription.length() <= MAX_FIELD) {
				account = withDescription;
			}
		}
		var payload = new StringBuilder().append(field("00", "01"))
			.append(field("26", account))
			.append(field("52", "0000"))
			.append(field("53", "986"));
		if (amount != null) {
			payload.append(field("54", amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()));
		}
		payload.append(field("58", "BR"))
			.append(field("59", merchantName))
			.append(field("60", merchantCity))
			.append(field("62", field("05", txid == null ? "***" : txid)))
			.append("6304");
		return payload + crc16(payload.toString());
	}

	/** CRC16-CCITT: polinômio 0x1021, valor inicial 0xFFFF; 4 dígitos hexadecimais maiúsculos. */
	public static String crc16(String data) {
		int crc = 0xFFFF;
		for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
			crc ^= (b & 0xFF) << 8;
			for (int i = 0; i < 8; i++) {
				crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
			}
			crc &= 0xFFFF;
		}
		return "%04X".formatted(crc);
	}

	/** Nome do recebedor (campo 59): sem acentos, maiúsculas, letras, dígitos e espaço, até 25. */
	public static String merchantName(String name) {
		return plainText(name, 25);
	}

	/** Cidade do recebedor (campo 60): mesmas regras do nome, até 15. */
	public static String merchantCity(String city) {
		return plainText(city, 15);
	}

	private static String plainText(String value, int max) {
		String text = Normalizer.normalize(value, Normalizer.Form.NFD)
			.replaceAll("\\p{M}", "")
			.replaceAll("[^A-Za-z0-9 ]", "")
			.replaceAll(" +", " ")
			.strip()
			.toUpperCase(Locale.ROOT);
		return text.length() <= max ? text : text.substring(0, max).strip();
	}

	private static String field(String id, String value) {
		if (value.length() > MAX_FIELD) {
			throw new IllegalArgumentException("Campo " + id + " do Pix passa de 99 caracteres");
		}
		return id + "%02d".formatted(value.length()) + value;
	}

}
