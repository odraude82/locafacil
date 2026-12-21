package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import br.com.locafacil.shared.BusinessException;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Limites por IP das rotas públicas (R-010.10). Folgados de propósito: em redes de celular, muitos
 * clientes dividem o mesmo IP. Conexões do próprio computador não contam (desenvolvimento e testes).
 */
@Component
class IpLimits {

	enum Action {

		LOGIN_FAILURE(30, Duration.ofMinutes(15)), SIGNUP(10, Duration.ofHours(1)),
		INVALID_INVITE(10, Duration.ofHours(1)),
		RESET_REQUEST(10, Duration.ofHours(1)), INVALID_RESET_TOKEN(10, Duration.ofHours(1));

		final int max;

		final Duration window;

		Action(int max, Duration window) {
			this.max = max;
			this.window = window;
		}

	}

	private final ClientIp clientIp;

	private final Map<Action, SlidingWindowLimiter> limiters = new EnumMap<>(Action.class);

	IpLimits(ClientIp clientIp, Clock clock) {
		this.clientIp = clientIp;
		for (Action action : Action.values()) {
			limiters.put(action, new SlidingWindowLimiter(action.max, action.window, clock));
		}
	}

	/** Recusa a requisição se o IP já atingiu o limite da ação. */
	void check(Action action, HttpServletRequest request) {
		if (!clientIp.isLocal(request) && limiters.get(action).isBlocked(clientIp.keyOf(request))) {
			throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
					"Muitas tentativas. Aguarde um pouco e tente de novo.");
		}
	}

	void record(Action action, HttpServletRequest request) {
		if (!clientIp.isLocal(request)) {
			limiters.get(action).record(clientIp.keyOf(request));
		}
	}

}
