package kz.worktrack.attendance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Attendance of one employee by day, newest first. Days without marks are not listed (FR-26). */
public record HistoryResponse(LocalDate from, LocalDate to, String timeZone, List<Day> days) {

	/** {@code workedMinutes} covers closed sessions only and excludes {@code breakMinutes}. */
	public record Day(LocalDate date, long workedMinutes, long breakMinutes, long lateMinutes,
			long earlyLeaveMinutes, Instant shiftStart, Instant shiftEnd, boolean needsReview, List<Session> sessions,
			List<RejectedAttempt> rejectedAttempts) {
	}

	/** {@code endedAt}, {@code durationMinutes} and {@code checkOutStatus} are null while the session is open. */
	public record Session(Long id, Instant startedAt, Instant endedAt, Long durationMinutes, String workplaceName,
			MarkStatus checkInStatus, MarkStatus checkOutStatus) {
	}

	public record RejectedAttempt(MarkType type, Instant recordedAt, String workplaceName, double distanceMeters) {
	}

}
