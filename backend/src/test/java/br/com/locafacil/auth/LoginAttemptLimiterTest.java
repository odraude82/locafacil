package br.com.locafacil.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTest {

	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-07T12:00:00Z"));

	private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);

	@Test
	void blocksAfterMaxFailuresWithinWindow() {
		failTimes("ana@ex.com", LoginAttemptLimiter.MAX_FAILURES - 1);
		assertThat(limiter.isBlocked("ana@ex.com")).isFalse();

		limiter.recordFailure("ana@ex.com");

		assertThat(limiter.isBlocked("ana@ex.com")).isTrue();
		assertThat(limiter.isBlocked("bia@ex.com")).isFalse();
	}

	@Test
	void unblocksWhenFailuresLeaveTheWindow() {
		failTimes("ana@ex.com", LoginAttemptLimiter.MAX_FAILURES);

		clock.advance(LoginAttemptLimiter.WINDOW);

		assertThat(limiter.isBlocked("ana@ex.com")).isFalse();
	}

	@Test
	void resetClearsFailures() {
		failTimes("ana@ex.com", LoginAttemptLimiter.MAX_FAILURES);

		limiter.reset("ana@ex.com");

		assertThat(limiter.isBlocked("ana@ex.com")).isFalse();
	}

	private void failTimes(String email, int times) {
		for (int i = 0; i < times; i++) {
			limiter.recordFailure(email);
			clock.advance(Duration.ofSeconds(1));
		}
	}

	static final class MutableClock extends Clock {

		private Instant now;

		MutableClock(Instant now) {
			this.now = now;
		}

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}

	}

}
