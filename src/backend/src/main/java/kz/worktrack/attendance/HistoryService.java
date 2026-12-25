package kz.worktrack.attendance;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;

import kz.worktrack.auth.AppUserRepository;
import kz.worktrack.common.InvalidInputException;
import kz.worktrack.common.NotFoundException;
import kz.worktrack.timecalc.ShiftPlan;
import kz.worktrack.timecalc.WorkInterval;
import kz.worktrack.timecalc.WorkdayCalculator;
import kz.worktrack.timecalc.WorkdayResult;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Attendance history with worked time (FR-22, FR-23, FR-26). A session belongs to the local day of its start. */
@Service
@Transactional(readOnly = true)
public class HistoryService {

	private static final int DEFAULT_DAYS = 30;

	private static final int MAX_DAYS = 92;

	private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);

	private static final LocalDate MAX_DATE = LocalDate.of(2100, 1, 1);

	private final AppUserRepository users;

	private final WorkSessionRepository sessions;

	private final AttendanceRecordRepository marks;

	private final Clock clock;

	HistoryService(AppUserRepository users, WorkSessionRepository sessions, AttendanceRecordRepository marks,
			Clock clock) {
		this.users = users;
		this.sessions = sessions;
		this.marks = marks;
		this.clock = clock;
	}

	/** Missing dates mean the last 30 days up to today or up to {@code to}. */
	public HistoryResponse history(Long userId, LocalDate from, LocalDate to) {
		ZoneId zone = users.findById(userId)
			.map(user -> ZoneId.of(user.getOrganization().getTimeZone()))
			.orElseThrow(() -> new NotFoundException("User not found"));
		LocalDate last = to != null ? to : LocalDate.now(clock.withZone(zone));
		checkSupported("to", last);
		LocalDate first = from != null ? from : last.minusDays(DEFAULT_DAYS - 1);
		checkSupported("from", first);
		if (first.isAfter(last)) {
			throw new InvalidInputException("from", "must not be later than to");
		}
		if (ChronoUnit.DAYS.between(first, last) >= MAX_DAYS) {
			throw new InvalidInputException("from", "the period must not be longer than " + MAX_DAYS + " days");
		}
		return new HistoryResponse(first, last, zone.getId(), days(userId, first, last, zone));
	}

	private static void checkSupported(String field, LocalDate date) {
		if (date.isBefore(MIN_DATE) || date.isAfter(MAX_DATE)) {
			throw new InvalidInputException(field, "is out of the supported range");
		}
	}

	private List<HistoryResponse.Day> days(Long userId, LocalDate first, LocalDate last, ZoneId zone) {
		Instant start = first.atStartOfDay(zone).toInstant();
		Instant end = last.plusDays(1).atStartOfDay(zone).toInstant();
		Map<LocalDate, List<WorkSession>> sessionsByDay = sessions.findStarted(userId, start, end)
			.stream()
			.collect(Collectors.groupingBy(session -> LocalDate.ofInstant(session.getStartedAt(), zone)));
		Map<Long, List<AttendanceRecord>> marksBySession = marks.findOfSessionsStarted(userId, start, end)
			.stream()
			.collect(Collectors.groupingBy(mark -> mark.getWorkSession().getId()));
		Map<LocalDate, List<AttendanceRecord>> rejectedByDay = marks.findWithoutSession(userId, start, end)
			.stream()
			.collect(Collectors.groupingBy(mark -> LocalDate.ofInstant(mark.getRecordedAt(), zone)));

		TreeSet<LocalDate> dates = new TreeSet<>(sessionsByDay.keySet());
		dates.addAll(rejectedByDay.keySet());
		List<HistoryResponse.Day> days = new ArrayList<>();
		for (LocalDate date : dates.descendingSet()) {
			days.add(day(date, sessionsByDay.getOrDefault(date, List.of()), marksBySession,
					rejectedByDay.getOrDefault(date, List.of())));
		}
		return days;
	}

	private static HistoryResponse.Day day(LocalDate date, List<WorkSession> sessions,
			Map<Long, List<AttendanceRecord>> marksBySession, List<AttendanceRecord> rejected) {
		ShiftPlan plan = sessions.stream()
			.map(WorkSession::getShiftPlan)
			.filter(Objects::nonNull)
			.findFirst()
			.orElse(null);
		List<WorkInterval> counted = sessions.stream()
			.filter(WorkSession::isCounted)
			.map(HistoryService::interval)
			.toList();
		WorkdayResult result = counted.isEmpty() ? new WorkdayResult(0, 0, 0, 0)
				: WorkdayCalculator.calculate(counted, plan);
		List<HistoryResponse.Session> items = sessions.stream()
			.map(session -> item(session, marksBySession.getOrDefault(session.getId(), List.of())))
			.toList();
		boolean needsReview = items.stream()
			.anyMatch(item -> item.checkInStatus() == MarkStatus.NEEDS_REVIEW
					|| item.checkOutStatus() == MarkStatus.NEEDS_REVIEW);
		return new HistoryResponse.Day(date, result.workedMinutes(), result.breakMinutes(), result.lateMinutes(),
				result.earlyLeaveMinutes(), plan == null ? null : plan.start(), plan == null ? null : plan.end(),
				needsReview, items,
				rejected.stream()
					.map(mark -> new HistoryResponse.RejectedAttempt(mark.getType(), mark.getRecordedAt(),
							mark.getWorkplace().getName(), mark.getDistanceMeters()))
					.toList());
	}

	private static HistoryResponse.Session item(WorkSession session, List<AttendanceRecord> marks) {
		WorkInterval interval = interval(session);
		Optional<AttendanceRecord> checkIn = find(marks, MarkType.CHECK_IN);
		return new HistoryResponse.Session(session.getId(),
				checkIn.map(AttendanceRecord::getRecordedAt).orElse(session.getStartedAt()), session.getStartedAt(),
				session.getEndedAt(), interval.isOpen() ? null : interval.duration().toMinutes(),
				session.getWorkplace().getName(), checkIn.map(AttendanceRecord::getStatus).orElse(null),
				find(marks, MarkType.CHECK_OUT).map(AttendanceRecord::getStatus).orElse(null), session.isCounted());
	}

	private static Optional<AttendanceRecord> find(List<AttendanceRecord> marks, MarkType type) {
		return marks.stream().filter(mark -> mark.getType() == type).findFirst();
	}

	private static WorkInterval interval(WorkSession session) {
		return new WorkInterval(session.getStartedAt(), session.getEndedAt());
	}

}
