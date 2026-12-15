package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

@Tag("spec-010")
class ClientIpTest {

	private static final String HEADER = "Fly-Client-IP";

	@Test
	@DisplayName("CA-010.13: com o cabeçalho configurado, o IP vem dele; sem a configuração, ele é ignorado")
	void readsHeaderOnlyWhenConfigured() {
		var request = request("172.16.0.1", "203.0.113.7");

		assertThat(new ClientIp(HEADER).keyOf(request)).isEqualTo("203.0.113.7");
		assertThat(new ClientIp("").keyOf(request)).isEqualTo("172.16.0.1");
	}

	@Test
	@DisplayName("CA-010.13: cabeçalho configurado mas ausente usa o IP da conexão")
	void fallsBackToConnection() {
		var request = new MockHttpServletRequest();
		request.setRemoteAddr("172.16.0.1");

		assertThat(new ClientIp(HEADER).keyOf(request)).isEqualTo("172.16.0.1");
	}

	@Test
	@DisplayName("R-010.11: IPv6 conta pela rede /64")
	void groupsIpv6ByNetwork() {
		var ip = new ClientIp(HEADER);

		String first = ip.keyOf(request("172.16.0.1", "2001:db8:1:2::1"));

		assertThat(ip.keyOf(request("172.16.0.1", "2001:db8:1:2:ffff::9"))).isEqualTo(first);
		assertThat(ip.keyOf(request("172.16.0.1", "2001:db8:1:3::1"))).isNotEqualTo(first);
	}

	@Test
	@DisplayName("R-010.11: só a conexão do próprio computador é local")
	void detectsLocalConnections() {
		assertThat(new ClientIp("").isLocal(request("127.0.0.1", "203.0.113.7"))).isTrue();
		assertThat(new ClientIp("").isLocal(request("0:0:0:0:0:0:0:1", "203.0.113.7"))).isTrue();
		assertThat(new ClientIp(HEADER).isLocal(request("127.0.0.1", "203.0.113.7"))).isFalse();
	}

	private static MockHttpServletRequest request(String remoteAddr, String header) {
		var request = new MockHttpServletRequest();
		request.setRemoteAddr(remoteAddr);
		request.addHeader(HEADER, header);
		return request;
	}

}
