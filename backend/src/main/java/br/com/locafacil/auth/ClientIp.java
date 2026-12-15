package br.com.locafacil.auth;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;

/**
 * IP de quem fez a requisição (R-010.11). Atrás de um proxy, vem do cabeçalho que ele garante (variável
 * CLIENT_IP_HEADER, no Fly.io {@code Fly-Client-IP}); sem a variável, da conexão. Só configure um
 * cabeçalho que o proxy sempre sobrescreve: o cliente poderia forjar qualquer outro.
 */
@Component
class ClientIp {

	private final String header;

	ClientIp(@Value("${app.client-ip-header}") String header) {
		this.header = header;
	}

	/** Chave para contar por IP. No IPv6 é a rede /64, porque cada cliente recebe uma inteira. */
	String keyOf(HttpServletRequest request) {
		String value = addressOf(request);
		try {
			InetAddress address = InetAddress.ofLiteral(value);
			return address instanceof Inet6Address
					? HexFormat.of().formatHex(Arrays.copyOf(address.getAddress(), 8)) + "/64"
					: address.getHostAddress();
		}
		catch (IllegalArgumentException e) {
			return value;
		}
	}

	boolean isLocal(HttpServletRequest request) {
		try {
			return InetAddress.ofLiteral(addressOf(request)).isLoopbackAddress();
		}
		catch (IllegalArgumentException e) {
			return false;
		}
	}

	private String addressOf(HttpServletRequest request) {
		String fromProxy = header.isBlank() ? null : request.getHeader(header);
		return fromProxy == null || fromProxy.isBlank() ? request.getRemoteAddr() : fromProxy.strip();
	}

}
