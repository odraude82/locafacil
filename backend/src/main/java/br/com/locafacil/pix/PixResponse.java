package br.com.locafacil.pix;

import java.math.BigDecimal;

import br.com.locafacil.owner.PixKeyType;

public record PixResponse(String payload, String qrCodeSvg, BigDecimal amount, String pixKey,
		PixKeyType pixKeyType) {
}
