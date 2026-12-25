package kz.worktrack.attendance;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import kz.worktrack.auth.AppUserRepository;
import kz.worktrack.auth.CurrentUser;
import kz.worktrack.common.ConflictException;
import kz.worktrack.common.InvalidInputException;
import kz.worktrack.common.NotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decisions about NEEDS_REVIEW marks (FR-20, ADR-19). An approval and a rejected check-out do not change the time.
 * A rejected check-in moves the start to the confirmed time, or the session is not counted.
 */
@Service
@Transactional
public class ReviewService {

	private final AppUserRepository users;

	private final AttendanceRecordRepository marks;

	private final MarkReviewRepository reviews;

	private final Clock clock;

	ReviewService(AppUserRepository users, AttendanceRecordRepository marks, MarkReviewRepository reviews,
			Clock clock) {
		this.users = users;
		this.marks = marks;
		this.reviews = reviews;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<PendingReviewResponse> pending(Long organizationId) {
		return marks.findNeedingReview(organizationId).stream().map(PendingReviewResponse::of).toList();
	}

	ReviewResponse approve(CurrentUser reviewer, Long markId, ApproveRequest request) {
		AttendanceRecord mark = lockPending(reviewer.organizationId(), markId);
		mark.resolve(MarkStatus.ACCEPTED);
		String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().strip();
		return save(mark, reviewer, ReviewDecision.APPROVED, comment, null, now());
	}

	ReviewResponse reject(CurrentUser reviewer, Long markId, RejectRequest request) {
		AttendanceRecord mark = lockPending(reviewer.organizationId(), markId);
		Instant now = now();
		Instant countedFrom = request.countedFrom() == null ? null
				: request.countedFrom().truncatedTo(ChronoUnit.MICROS);
		if (countedFrom != null) {
			checkCountedFrom(countedFrom, mark, now);
		}
		if (mark.getType() == MarkType.CHECK_IN) {
			if (countedFrom != null) {
				mark.getWorkSession().startFrom(countedFrom);
			}
			else {
				mark.getWorkSession().exclude(now);
			}
		}
		mark.resolve(MarkStatus.REJECTED);
		return save(mark, reviewer, ReviewDecision.REJECTED, request.comment().strip(), countedFrom, now);
	}

	/** The same lock as for check-in and check-out: a decision never meets a parallel mark or another decision. */
	private AttendanceRecord lockPending(Long organizationId, Long markId) {
		Long employeeId = marks.findUserId(markId, organizationId).orElseThrow(ReviewService::notFound);
		users.findByIdForUpdate(employeeId).orElseThrow(ReviewService::notFound);
		AttendanceRecord mark = marks.findById(markId).orElseThrow(ReviewService::notFound);
		if (mark.getStatus() != MarkStatus.NEEDS_REVIEW) {
			throw new ConflictException("The mark does not need a review");
		}
		return mark;
	}

	private static void checkCountedFrom(Instant countedFrom, AttendanceRecord mark, Instant now) {
		if (mark.getType() != MarkType.CHECK_IN) {
			throw new InvalidInputException("countedFrom", "is allowed only for a check-in");
		}
		if (countedFrom.isBefore(mark.getRecordedAt())) {
			throw new InvalidInputException("countedFrom", "must not be before the check-in");
		}
		Instant end = mark.getWorkSession().getEndedAt();
		if (countedFrom.isAfter(end != null ? end : now)) {
			throw new InvalidInputException("countedFrom", "must not be after the end of the session or in the future");
		}
		ZoneId zone = ZoneId.of(mark.getUser().getOrganization().getTimeZone());
		if (!LocalDate.ofInstant(countedFrom, zone).equals(LocalDate.ofInstant(mark.getRecordedAt(), zone))) {
			throw new InvalidInputException("countedFrom", "must be on the day of the check-in");
		}
	}

	private ReviewResponse save(AttendanceRecord mark, CurrentUser reviewer, ReviewDecision decision, String comment,
			Instant countedFrom, Instant now) {
		return ReviewResponse.of(reviews.save(new MarkReview(mark, users.getReferenceById(reviewer.id()), decision,
				comment, countedFrom, now)));
	}

	/** PostgreSQL keeps microseconds. */
	private Instant now() {
		return clock.instant().truncatedTo(ChronoUnit.MICROS);
	}

	private static NotFoundException notFound() {
		return new NotFoundException("Mark not found");
	}

}
