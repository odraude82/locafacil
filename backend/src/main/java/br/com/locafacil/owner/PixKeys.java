package br.com.locafacil.owner;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import br.com.locafacil.shared.Cpf;
import br.com.locafacil.shared.Phones;

/**
 * Valida e normaliza chaves Pix para o formato usado no BR Code.
 */
final class PixKeys {

	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

	private static final Pattern RANDOM = Pattern
		.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

	private static final Pattern CNPJ = Pattern.compile("^[0-9A-Z]{12}[0-9]{2}$");

	private PixKeys() {
	}

	/**
	 * Devolve a chave normalizada, ou vazio se ela for inválida para o tipo.
	 */
	static Optional<String> normalize(PixKeyType type, String raw) {
		String value = raw.strip();
		return switch (type) {
			case CPF -> Cpf.normalize(value);
			case CNPJ -> Optional.of(value.replaceAll("[./\\-\\s]", "").toUpperCase(Locale.ROOT))
				.filter(PixKeys::isValidCnpj);
			case EMAIL -> Optional.of(value.toLowerCase(Locale.ROOT))
				.filter(v -> v.length() <= 77 && EMAIL.matcher(v).matches());
			case PHONE -> Phones.normalize(value);
			case RANDOM -> Optional.of(value.toLowerCase(Locale.ROOT)).filter(v -> RANDOM.matcher(v).matches());
		};
	}

	/**
	 * Aceita CNPJ numérico e alfanumérico (Receita Federal, a partir de julho/2026): o valor de cada
	 * caractere é o código ASCII menos 48.
	 */
	static boolean isValidCnpj(String cnpj) {
		if (!CNPJ.matcher(cnpj).matches() || cnpj.chars().distinct().count() == 1) {
			return false;
		}
		return cnpjDigit(cnpj, 12) == cnpj.charAt(12) - '0' && cnpjDigit(cnpj, 13) == cnpj.charAt(13) - '0';
	}

	private static int cnpjDigit(String cnpj, int length) {
		int sum = 0;
		int weight = 2;
		for (int i = length - 1; i >= 0; i--) {
			sum += (cnpj.charAt(i) - '0') * weight;
			weight = weight == 9 ? 2 : weight + 1;
		}
		int rest = sum % 11;
		return rest < 2 ? 0 : 11 - rest;
	}

}
