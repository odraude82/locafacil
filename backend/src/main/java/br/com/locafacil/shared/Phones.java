package br.com.locafacil.shared;

import java.util.Optional;

/**
 * Telefones brasileiros no formato internacional usado pelo Pix e pelo WhatsApp: +55DDNNNNNNNNN.
 */
public final class Phones {

	private Phones() {
	}

	/** Aceita com ou sem +55 e pontuação; devolve vazio se não for um telefone com DDD válido. */
	public static Optional<String> normalize(String raw) {
		String digits = raw.replaceAll("[^0-9]", "");
		if (digits.length() == 10 || digits.length() == 11) {
			digits = "55" + digits;
		}
		if ((digits.length() == 12 || digits.length() == 13) && digits.startsWith("55") && digits.charAt(2) != '0') {
			return Optional.of("+" + digits);
		}
		return Optional.empty();
	}

}
