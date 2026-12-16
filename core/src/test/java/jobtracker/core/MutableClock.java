package jobtracker.core;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Clock dei test: si sposta in avanti con {@link #advance(Duration)}; ricordati di {@link #reset()}. */
public class MutableClock extends Clock {

	private volatile Duration offset = Duration.ZERO;

	public void advance(Duration d) {
		offset = offset.plus(d);
	}

	/** Porta l'orologio a un istante assoluto (l'orologio continua poi a scorrere); {@link #reset()} torna al reale. */
	public void set(Instant instant) {
		offset = Duration.between(Instant.now(), instant);
	}

	public void reset() {
		offset = Duration.ZERO;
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
		return Instant.now().plus(offset);
	}
}
