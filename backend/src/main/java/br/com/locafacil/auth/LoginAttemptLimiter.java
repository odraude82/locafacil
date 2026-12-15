package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import br.com.locafacil.shared.BusinessException;

/**
 * Limita tentativas de login com senha errada por e-mail.
 */
@Component
class LoginAttemptLimiter {

	static final int MAX_FAILURES = 5;

	static final Duration WINDOW = Duration.ofMinutes(15);

	private final SlidingWindowLimiter failures;

	LoginAttemptLimiter(Clock clock) {
		this.failures = new SlidingWindowLimiter(MAX_FAILURES, WINDOW, clock);
	}

	boolean isBlocked(String email) {
		return failures.isBlocked(email);
	}

	void recordFailure(String email) {
		failures.record(email);
	}

	void reset(String email) {
		failures.reset(email);
	}

	static BusinessException tooManyAttempts() {
		return new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_LOGIN_ATTEMPTS",
				"Muitas tentativas. Aguarde alguns minutos e tente de novo.");
	}

}
