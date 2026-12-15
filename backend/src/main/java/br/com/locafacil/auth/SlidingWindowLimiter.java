package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Conta ocorrências por chave numa janela de tempo, em memória (uma instância só). */
final class SlidingWindowLimiter {

	private final int max;

	private final Duration window;

	private final Clock clock;

	private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

	SlidingWindowLimiter(int max, Duration window, Clock clock) {
		this.max = max;
		this.window = window;
		this.clock = clock;
	}

	boolean isBlocked(String key) {
		Deque<Instant> found = hits.get(key);
		if (found == null) {
			return false;
		}
		synchronized (found) {
			prune(found);
			return found.size() >= max;
		}
	}

	void record(String key) {
		Deque<Instant> found = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
		synchronized (found) {
			prune(found);
			found.addLast(clock.instant());
		}
	}

	/** Conta a ocorrência se ainda couber no limite; verificar e contar é uma operação só. */
	boolean tryAcquire(String key) {
		Deque<Instant> found = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
		synchronized (found) {
			prune(found);
			if (found.size() >= max) {
				return false;
			}
			found.addLast(clock.instant());
			return true;
		}
	}

	void reset(String key) {
		hits.remove(key);
	}

	private void prune(Deque<Instant> found) {
		Instant limit = clock.instant().minus(window);
		while (!found.isEmpty() && !found.peekFirst().isAfter(limit)) {
			found.removeFirst();
		}
	}

}
