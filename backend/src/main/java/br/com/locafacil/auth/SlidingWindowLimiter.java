package br.com.locafacil.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;

/**
 * Conta ocorrências por chave numa janela de tempo, em memória (uma instância só). As operações do mapa
 * são atômicas por chave, inclusive o descarte das vencidas.
 */
final class SlidingWindowLimiter {

	private final int max;

	private final Duration window;

	private final Clock clock;

	private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

	private volatile Instant nextSweep;

	SlidingWindowLimiter(int max, Duration window, Clock clock) {
		this.max = max;
		this.window = window;
		this.clock = clock;
		this.nextSweep = clock.instant().plus(window);
	}

	boolean isBlocked(String key) {
		var blocked = new AtomicBoolean();
		hits.computeIfPresent(key, (k, found) -> {
			Deque<Instant> recent = prune(found);
			blocked.set(recent != null && recent.size() >= max);
			return recent;
		});
		return blocked.get();
	}

	void record(String key) {
		sweep();
		hits.compute(key, (k, found) -> add(found));
	}

	/** Conta a ocorrência se ainda couber no limite; verificar e contar é uma operação só. */
	boolean tryAcquire(String key) {
		sweep();
		var acquired = new AtomicBoolean();
		hits.compute(key, (k, found) -> {
			Deque<Instant> recent = found == null ? null : prune(found);
			if (recent != null && recent.size() >= max) {
				return recent;
			}
			acquired.set(true);
			return add(recent);
		});
		return acquired.get();
	}

	void reset(String key) {
		hits.remove(key);
	}

	int size() {
		return hits.size();
	}

	private Deque<Instant> add(@Nullable Deque<Instant> found) {
		Deque<Instant> recent = found == null ? null : prune(found);
		if (recent == null) {
			recent = new ArrayDeque<>();
		}
		recent.addLast(clock.instant());
		return recent;
	}

	/** Tira as ocorrências fora da janela; sem nenhuma, devolve null, e o mapa descarta a chave. */
	private @Nullable Deque<Instant> prune(Deque<Instant> found) {
		Instant limit = clock.instant().minus(window);
		while (!found.isEmpty() && !found.peekFirst().isAfter(limit)) {
			found.removeFirst();
		}
		return found.isEmpty() ? null : found;
	}

	/** Uma vez por janela, descarta as chaves que não voltaram, para a memória não crescer sem fim. */
	private void sweep() {
		Instant now = clock.instant();
		if (now.isBefore(nextSweep)) {
			return;
		}
		nextSweep = now.plus(window);
		for (String key : hits.keySet()) {
			hits.computeIfPresent(key, (k, found) -> prune(found));
		}
	}

}
