package kz.worktrack.attendance;

import java.time.Instant;

/** Saved mark; {@code sessionId} is null for a rejected mark, which does not open or close a session. */
public record MarkResponse(Long id, MarkType type, MarkStatus status, double distanceMeters, double accuracyMeters,
		Instant recordedAt, Long workplaceId, String workplaceName, Long sessionId) {

	static MarkResponse of(AttendanceRecord mark) {
		WorkSession session = mark.getWorkSession();
		return new MarkResponse(mark.getId(), mark.getType(), mark.getStatus(), mark.getDistanceMeters(),
				mark.getAccuracyMeters(), mark.getRecordedAt(), mark.getWorkplace().getId(),
				mark.getWorkplace().getName(), session == null ? null : session.getId());
	}

}
