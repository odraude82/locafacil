package br.com.locafacil.shared;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Criptografa CPFs em repouso com AES-256-GCM. Formato gravado: "v1:" + Base64(IV de 12 bytes +
 * texto cifrado com tag). O prefixo de versão permite trocar a chave no futuro.
 */
@Component
@EnableConfigurationProperties(CryptoProperties.class)
public class CpfCipher {

	private static final String VERSION = "v1:";

	private static final int IV_BYTES = 12;

	private static final int TAG_BITS = 128;

	private final SecretKey key;

	private final SecureRandom random = new SecureRandom();

	public CpfCipher(CryptoProperties properties) {
		byte[] raw;
		try {
			raw = Base64.getDecoder().decode(properties.cpfKey().strip());
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalStateException("CPF_ENCRYPTION_KEY não está em Base64");
		}
		if (raw.length != 32) {
			throw new IllegalStateException("CPF_ENCRYPTION_KEY deve ter 32 bytes (256 bits) em Base64");
		}
		this.key = new SecretKeySpec(raw, "AES");
	}

	public String encrypt(String plain) {
		byte[] iv = new byte[IV_BYTES];
		random.nextBytes(iv);
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
			byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			byte[] out = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
			return VERSION + Base64.getEncoder().encodeToString(out);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Falha ao criptografar", ex);
		}
	}

	public String decrypt(String stored) {
		if (!stored.startsWith(VERSION)) {
			throw new IllegalStateException("Formato de dado criptografado desconhecido");
		}
		byte[] data = Base64.getDecoder().decode(stored.substring(VERSION.length()));
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES));
			return new String(cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES), StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException ex) {
			// Não inclui o dado na mensagem: pode ser um CPF.
			throw new IllegalStateException("Falha ao descriptografar (chave errada ou dado alterado)");
		}
	}

}
