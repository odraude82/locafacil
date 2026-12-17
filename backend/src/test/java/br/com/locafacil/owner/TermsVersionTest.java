package br.com.locafacil.owner;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("spec-012")
class TermsVersionTest {

	@Test
	@DisplayName("CA-012.4: a versão gravada no aceite é a mesma exibida nas páginas")
	void sameVersionInBackendAndFrontend() throws IOException {
		String legalInfo = Files.readString(Path.of("../frontend/src/app/features/legal/legal-info.ts"));

		assertThat(legalInfo).contains("LEGAL_VERSION = '" + Terms.CURRENT_VERSION + "'");
	}

}
