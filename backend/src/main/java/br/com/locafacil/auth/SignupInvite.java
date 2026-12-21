package br.com.locafacil.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Código de convite exigido no cadastro (spec 013). Sem SIGNUP_CODE, ninguém cria conta. */
@Component
class SignupInvite {

	private final byte[] code;

	SignupInvite(@Value("${app.signup.invite-code}") String code) {
		this.code = bytes(code);
	}

	/** Compara em tempo constante, para o tempo de resposta não ajudar a adivinhar o código. */
	boolean accepts(@Nullable String candidate) {
		return code.length > 0 && candidate != null && MessageDigest.isEqual(code, bytes(candidate));
	}

	private static byte[] bytes(String value) {
		return value.strip().getBytes(StandardCharsets.UTF_8);
	}

}
