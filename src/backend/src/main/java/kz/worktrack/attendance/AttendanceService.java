package kz.worktrack.attendance;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Optional;

import kz.worktrack.auth.AppUser;
import kz.worktrack.auth.AppUserRepository;
import kz.worktrack.common.ConflictException;
import kz.worktrack.organization.Organization;
import kz.worktrack.timecalc.ShiftPlan;
import kz.worktrack.workplace.Workplace;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Check-in and check-out (FR-12 to FR-18). A mark and its session are saved in one transaction (NFR-08).
 * NEEDS_REVIEW opens and closes a session like ACCEPTED; REJECTED is stored but changes no session (ADR-15).
 */
@Service
public class AttendanceService {

	private final AppUserRepository users;

	private final WorkSessionRepository sessions;

	private final AttendanceRecordRepository marks;

	private final Clock clock;

	AttendanceService(AppUserRepository users, WorkSessionRepository sessions, AttendanceRecordRepository marks,
			Clock clock) {
		this.users = users;
		this.sessions = sessions;
		this.marks = marks;
		this.clock = clock;
	}

	@Transactional
	MarkResponse checkIn(Long userId, MarkRequest request) {
		AppUser user = lockActiveUser(userId);
		Optional<MarkResponse> repeated = findRepeated(userId, request, MarkType.CHECK_IN);
		if (repeated.isPresent()) {
			return repeated.get();
		}
		if (sessions.findByUserIdAndEndedAtIsNull(userId).isPresent()) {
			throw new ConflictException("A work session is already open");
		}
		Workplace workplace = closestWorkplace(user, request);
		double distance = distance(workplace, request);
		MarkStatus status = decide(user, workplace, request, distance);
		Instant now = now();
		WorkSession session = status == MarkStatus.REJECTED ? null
				: sessions.save(new WorkSession(user, workplace, now, shiftPlan(user, now)));
		return save(user, workplace, session, MarkType.CHECK_IN, status, request, distance, now);
	}

	@Transactional
	MarkResponse checkOut(Long userId, MarkRequest request) {
		AppUser user = lockActiveUser(userId);
		Optional<MarkResponse> repeated = findRepeated(userId, request, MarkType.CHECK_OUT);
		if (repeated.isPresent()) {
			return repeated.get();
		}
		WorkSession session = sessions.findByUserIdAndEndedAtIsNull(userId)
			.orElseThrow(() -> new ConflictException("There is no open work session"));
		Workplace workplace = session.getWorkplace();
		double distance = distance(workplace, request);
		MarkStatus status = decide(user, workplace, request, distance);
		Instant now = now();
		if (status == MarkStatus.REJECTED) {
			return save(user, workplace, null, MarkType.CHECK_OUT, status, request, distance, now);
		}
		session.close(now);
		return save(user, workplace, session, MarkType.CHECK_OUT, status, request, distance, now);
	}

	@Transactional(readOnly = true)
	public CurrentAttendanceResponse current(Long userId) {
		return marks.findCheckInOfOpenSession(userId)
			.map(CurrentAttendanceResponse::of)
			.orElseGet(() -> new CurrentAttendanceResponse(null));
	}

	/** Marks of one user are processed one by one. The token may be older than a deactivation, so it is checked here. */
	private AppUser lockActiveUser(Long userId) {
		return users.findByIdForUpdate(userId)
			.filter(AppUser::isActive)
			.orElseThrow(() -> new AccessDeniedException("User is not active"));
	}

	private Optional<MarkResponse> findRepeated(Long userId, MarkRequest request, MarkType type) {
		Optional<AttendanceRecord> saved = marks.findByUserIdAndClientRequestId(userId, request.requestId());
		if (saved.filter(mark -> mark.getType() != type).isPresent()) {
			throw new ConflictException("This request ID is already used for another action");
		}
		return saved.map(MarkResponse::of);
	}

	/** With overlapping zones of different size the border is compared, not the centre. */
	private static Workplace closestWorkplace(AppUser user, MarkRequest request) {
		return user.getWorkplaces()
			.stream()
			.filter(Workplace::isActive)
			.min(Comparator
				.comparingDouble((Workplace workplace) -> distance(workplace, request) - workplace.getRadiusMeters())
				.thenComparing(Workplace::getId))
			.orElseThrow(() -> new ConflictException("No active workplace is assigned"));
	}

	private static double distance(Workplace workplace, MarkRequest request) {
		return GeoDistance.meters(workplace.getLatitude(), workplace.getLongitude(), request.latitude(),
				request.longitude());
	}

	private static MarkStatus decide(AppUser user, Workplace workplace, MarkRequest request, double distance) {
		return GeofencePolicy.decide(distance, workplace.getRadiusMeters(), request.accuracyMeters(),
				user.getOrganization().getGpsAccuracyThresholdMeters());
	}

	private static Optional<ShiftPlan> shiftPlan(AppUser user, Instant now) {
		Organization organization = user.getOrganization();
		return ShiftPlan.of(user.getWorkSchedule(), now, ZoneId.of(organization.getTimeZone()),
				organization.getGracePeriodMinutes());
	}

	private MarkResponse save(AppUser user, Workplace workplace, WorkSession session, MarkType type,
			MarkStatus status, MarkRequest request, double distance, Instant now) {
		return MarkResponse.of(marks.save(new AttendanceRecord(user, workplace, session, request.requestId(), type,
				status, request.latitude(), request.longitude(), request.accuracyMeters(), distance, now)));
	}

	/** PostgreSQL keeps microseconds; a repeated request must return exactly the same time. */
	private Instant now() {
		return clock.instant().truncatedTo(ChronoUnit.MICROS);
	}

}
