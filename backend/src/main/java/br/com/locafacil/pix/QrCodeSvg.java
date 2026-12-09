package br.com.locafacil.pix;

import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

/**
 * QR Code em SVG, desenhado a partir da matriz do ZXing: um quadrado de 1x1 por módulo escuro, com a
 * margem branca de 4 módulos exigida pelo padrão.
 */
public final class QrCodeSvg {

	private QrCodeSvg() {
	}

	public static String render(String text) {
		try {
			var matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
					Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 4));
			int width = matrix.getWidth();
			int height = matrix.getHeight();
			var path = new StringBuilder();
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					if (matrix.get(x, y)) {
						path.append('M').append(x).append(',').append(y).append("h1v1h-1z");
					}
				}
			}
			return """
					<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d" shape-rendering="crispEdges">\
					<rect width="100%%" height="100%%" fill="#fff"/><path fill="#000" d="%s"/></svg>"""
				.formatted(width, height, path);
		}
		catch (WriterException e) {
			throw new IllegalStateException("Não foi possível gerar o QR Code", e);
		}
	}

}
