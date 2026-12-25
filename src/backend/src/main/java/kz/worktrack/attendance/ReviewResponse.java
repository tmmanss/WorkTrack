package kz.worktrack.attendance;

import java.time.Instant;

/** Saved decision and the session after it; {@code counted} is false when the time of the session is not counted. */
public record ReviewResponse(Long markId, MarkStatus status, ReviewDecision decision, String comment,
		Instant countedFrom, Instant decidedAt, Long reviewerId, Long sessionId, Instant sessionStartedAt,
		Instant sessionEndedAt, boolean counted) {

	static ReviewResponse of(MarkReview review) {
		AttendanceRecord mark = review.getAttendanceRecord();
		WorkSession session = mark.getWorkSession();
		return new ReviewResponse(mark.getId(), mark.getStatus(), review.getDecision(), review.getComment(),
				review.getCountedFrom(), review.getDecidedAt(), review.getReviewer().getId(), session.getId(),
				session.getStartedAt(), session.getEndedAt(), session.isCounted());
	}

}
