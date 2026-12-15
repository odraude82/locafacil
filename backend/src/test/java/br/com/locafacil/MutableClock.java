package br.com.locafacil;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Relógio de teste: "hoje" é o que o teste mandar, no fuso de negócio (America/Sao_Paulo).
 */
public class MutableClock extends Clock {

	private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

	private volatile Instant instant = Instant.now();

	public void setToday(LocalDate today) {
		this.instant = today.atTime(10, 0).atZone(ZONE).toInstant();
	}

	public void advance(Duration duration) {
		this.instant = instant.plus(duration);
	}

	@Override
	public ZoneId getZone() {
		return ZONE;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return Clock.fixed(instant, zone);
	}

	@Override
	public Instant instant() {
		return instant;
	}

}
