package kz.worktrack.timecalc;

import java.time.Duration;
import java.time.Instant;

/** Time between check-in and check-out; {@code end} is null while the session is open. */
public record WorkInterval(Instant start, Instant end) {

	public boolean isOpen() {
		return end == null;
	}

	/** Zero for an open interval. */
	public Duration duration() {
		return isOpen() ? Duration.ZERO : Duration.between(start, end);
	}

}
