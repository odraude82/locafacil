package br.com.locafacil.shared;

import java.util.Optional;

/**
 * CPF: validação dos dígitos verificadores, normalização e máscara para exibição.
 */
public final class Cpf {

	private Cpf() {
	}

	/** Remove pontuação e devolve os 11 dígitos, ou vazio se o CPF for inválido. */
	public static Optional<String> normalize(String raw) {
		return Optional.of(raw.strip().replaceAll("[.\\-\\s]", "")).filter(Cpf::isValid);
	}

	public static boolean isValid(String cpf) {
		if (!cpf.matches("^[0-9]{11}$") || cpf.chars().distinct().count() == 1) {
			return false;
		}
		return checkDigit(cpf, 9, 10) == cpf.charAt(9) - '0' && checkDigit(cpf, 10, 11) == cpf.charAt(10) - '0';
	}

	/** Máscara para respostas e telas: 52998224725 -> ***.982.247-**. */
	public static String mask(String digits) {
		return "***." + digits.substring(3, 6) + "." + digits.substring(6, 9) + "-**";
	}

	private static int checkDigit(String digits, int length, int firstWeight) {
		int sum = 0;
		for (int i = 0; i < length; i++) {
			sum += (digits.charAt(i) - '0') * (firstWeight - i);
		}
		int rest = (sum * 10) % 11;
		return rest == 10 ? 0 : rest;
	}

}
