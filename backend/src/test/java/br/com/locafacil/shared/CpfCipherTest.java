package br.com.locafacil.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class CpfCipherTest {

	private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

	private final CpfCipher cipher = new CpfCipher(new CryptoProperties(KEY));

	@Test
	void roundTripsWithoutStoringThePlainValue() {
		String stored = cipher.encrypt("52998224725");

		assertThat(stored).startsWith("v1:").doesNotContain("52998224725");
		assertThat(cipher.decrypt(stored)).isEqualTo("52998224725");
	}

	@Test
	void sameCpfEncryptsDifferentlyEachTime() {
		assertThat(cipher.encrypt("52998224725")).isNotEqualTo(cipher.encrypt("52998224725"));
	}

	@Test
	void detectsTamperingAndWrongKey() {
		String stored = cipher.encrypt("52998224725");
		byte[] data = Base64.getDecoder().decode(stored.substring(3));
		data[data.length - 1] ^= 1;
		String tampered = "v1:" + Base64.getEncoder().encodeToString(data);

		var otherKey = new byte[32];
		otherKey[0] = 1;
		var otherCipher = new CpfCipher(new CryptoProperties(Base64.getEncoder().encodeToString(otherKey)));

		assertThatThrownBy(() -> cipher.decrypt(tampered)).hasMessageNotContaining("52998224725");
		assertThatThrownBy(() -> otherCipher.decrypt(stored)).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void rejectsKeysThatAreNotAes256() {
		String shortKey = Base64.getEncoder().encodeToString(new byte[16]);

		assertThatThrownBy(() -> new CpfCipher(new CryptoProperties(shortKey))).hasMessageContaining("32 bytes");
		assertThatThrownBy(() -> new CpfCipher(new CryptoProperties("não é base64"))).hasMessageContaining("Base64");
	}

}
