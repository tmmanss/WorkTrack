package kz.worktrack.attendance;

import java.time.Instant;

/** Open session of the employee; {@code session} is null when there is none. */
public record CurrentAttendanceResponse(OpenSession session) {

	public record OpenSession(Long id, Instant startedAt, Long workplaceId, String workplaceName,
			MarkStatus checkInStatus) {
	}

	static CurrentAttendanceResponse of(AttendanceRecord checkIn) {
		WorkSession session = checkIn.getWorkSession();
		return new CurrentAttendanceResponse(new OpenSession(session.getId(), session.getStartedAt(),
				session.getWorkplace().getId(), session.getWorkplace().getName(), checkIn.getStatus()));
	}

}
