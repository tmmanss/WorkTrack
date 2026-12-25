package kz.worktrack.attendance;

import java.time.Instant;

import kz.worktrack.workplace.Workplace;

/** NEEDS_REVIEW mark with the data for a decision; {@code sessionEndedAt} is null while the session is open. */
public record PendingReviewResponse(Long markId, MarkType type, Instant recordedAt, Long employeeId,
		String employeeName, Long workplaceId, String workplaceName, double radiusMeters, double distanceMeters,
		double accuracyMeters, double latitude, double longitude, Instant sessionStartedAt, Instant sessionEndedAt) {

	static PendingReviewResponse of(AttendanceRecord mark) {
		Workplace workplace = mark.getWorkplace();
		WorkSession session = mark.getWorkSession();
		return new PendingReviewResponse(mark.getId(), mark.getType(), mark.getRecordedAt(), mark.getUser().getId(),
				mark.getUser().getFullName(), workplace.getId(), workplace.getName(), workplace.getRadiusMeters(),
				mark.getDistanceMeters(), mark.getAccuracyMeters(), mark.getLatitude(), mark.getLongitude(),
				session.getStartedAt(), session.getEndedAt());
	}

}
