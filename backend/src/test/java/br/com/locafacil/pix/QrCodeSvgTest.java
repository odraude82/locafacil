package br.com.locafacil.pix;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

@Tag("spec-006")
class QrCodeSvgTest {

	private static final Pattern MODULE = Pattern.compile("M(\\d+),(\\d+)h1v1h-1z");

	private static final Pattern SIZE = Pattern.compile("viewBox=\"0 0 (\\d+) (\\d+)\"");

	@Test
	@DisplayName("CA-006.6: o QR Code em SVG, lido de volta, devolve exatamente o copia e cola")
	void svgDecodesToPayload() throws Exception {
		String payload = new PixPayload("+5511987654321", "ANA SOUZA", "CAMPINAS", new BigDecimal("1920.00"),
				"LF1042", "Aluguel 01/2027")
			.encode();

		String svg = QrCodeSvg.render(payload);

		assertThat(svg).startsWith("<svg").contains("xmlns=\"http://www.w3.org/2000/svg\"");
		assertThat(decode(svg)).isEqualTo(payload);
	}

	/** Converte o SVG de volta numa imagem (cada módulo vira 4x4 pixels) e lê com o leitor do ZXing. */
	private static String decode(String svg) throws Exception {
		var size = SIZE.matcher(svg);
		assertThat(size.find()).isTrue();
		int modules = Integer.parseInt(size.group(1));
		int scale = 4;
		int width = modules * scale;
		int[] pixels = new int[width * width];
		java.util.Arrays.fill(pixels, 0xFFFFFFFF);
		var module = MODULE.matcher(svg);
		while (module.find()) {
			int x = Integer.parseInt(module.group(1));
			int y = Integer.parseInt(module.group(2));
			for (int dy = 0; dy < scale; dy++) {
				for (int dx = 0; dx < scale; dx++) {
					pixels[(y * scale + dy) * width + x * scale + dx] = 0xFF000000;
				}
			}
		}
		var bitmap = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(width, width, pixels)));
		return new QRCodeReader().decode(bitmap).getText();
	}

}
