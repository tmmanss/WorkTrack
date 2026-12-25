package kz.worktrack.attendance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Attendance of one employee by day, newest first. Days without marks are not listed (FR-26). */
public record HistoryResponse(LocalDate from, LocalDate to, String timeZone, List<Day> days) {

	/** {@code workedMinutes} covers closed counted sessions only and excludes {@code breakMinutes}. */
	public record Day(LocalDate date, long workedMinutes, long breakMinutes, long lateMinutes,
			long earlyLeaveMinutes, Instant shiftStart, Instant shiftEnd, boolean needsReview, List<Session> sessions,
			List<RejectedAttempt> rejectedAttempts) {
	}

	/**
	 * {@code endedAt} and {@code durationMinutes} are null while the session is open. {@code checkedInAt} differs from
	 * {@code startedAt} when an administrator confirmed another start. {@code counted} is false after a rejected
	 * check-in; such a session can have an end without a check-out, then {@code checkOutStatus} is null (ADR-19).
	 */
	public record Session(Long id, Instant checkedInAt, Instant startedAt, Instant endedAt, Long durationMinutes,
			String workplaceName, MarkStatus checkInStatus, MarkStatus checkOutStatus, boolean counted) {
	}

	public record RejectedAttempt(MarkType type, Instant recordedAt, String workplaceName, double distanceMeters) {
	}

}
