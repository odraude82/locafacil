package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import br.com.locafacil.MutableClock;

@Tag("spec-010")
class SlidingWindowLimiterTest {

	private final MutableClock clock = new MutableClock();

	private final SlidingWindowLimiter limiter = new SlidingWindowLimiter(2, Duration.ofHours(1), clock);

	@Test
	@DisplayName("tryAcquire conta até o limite e libera quando a janela passa")
	void acquiresUpToMax() {
		assertThat(limiter.tryAcquire("a")).isTrue();
		assertThat(limiter.tryAcquire("a")).isTrue();
		assertThat(limiter.tryAcquire("a")).isFalse();
		assertThat(limiter.isBlocked("a")).isTrue();
		assertThat(limiter.tryAcquire("b")).isTrue();

		clock.advance(Duration.ofHours(1));

		assertThat(limiter.isBlocked("a")).isFalse();
		assertThat(limiter.tryAcquire("a")).isTrue();
	}

	@Test
	@DisplayName("R-010.12: chaves vencidas são descartadas mesmo que não voltem")
	void discardsExpiredKeys() {
		for (int i = 0; i < 100; i++) {
			limiter.record("ip-" + i);
		}
		clock.advance(Duration.ofHours(1));

		limiter.record("novo");

		assertThat(limiter.size()).isEqualTo(1);
	}

}
