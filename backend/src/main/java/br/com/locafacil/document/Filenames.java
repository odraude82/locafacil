package br.com.locafacil.document;

import org.jspecify.annotations.Nullable;

/** Nome do arquivo como o navegador mandou, sem caminho nem caracteres de controle (R-004b.4). */
final class Filenames {

	static final int MAX_LENGTH = 255;

	private Filenames() {
	}

	static String clean(@Nullable String original, String fallback) {
		if (original == null) {
			return fallback;
		}
		String name = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1)
			.replaceAll("\\p{Cntrl}", "")
			.strip();
		if (name.isEmpty()) {
			return fallback;
		}
		return name.length() <= MAX_LENGTH ? name : name.substring(0, MAX_LENGTH);
	}

}
