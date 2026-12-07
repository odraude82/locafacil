package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Limita tentativas de login com senha errada por e-mail, em memória (uma instância só).
 */
@Component
class LoginAttemptLimiter {

	static final int MAX_FAILURES = 5;

	static final Duration WINDOW = Duration.ofMinutes(15);

	private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

	private final Clock clock;

	LoginAttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	boolean isBlocked(String email) {
		Deque<Instant> attempts = failures.get(email);
		if (attempts == null) {
			return false;
		}
		synchronized (attempts) {
			prune(attempts);
			return attempts.size() >= MAX_FAILURES;
		}
	}

	void recordFailure(String email) {
		Deque<Instant> attempts = failures.computeIfAbsent(email, k -> new ArrayDeque<>());
		synchronized (attempts) {
			prune(attempts);
			attempts.addLast(clock.instant());
		}
	}

	void reset(String email) {
		failures.remove(email);
	}

	private void prune(Deque<Instant> attempts) {
		Instant limit = clock.instant().minus(WINDOW);
		while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(limit)) {
			attempts.removeFirst();
		}
	}

}
