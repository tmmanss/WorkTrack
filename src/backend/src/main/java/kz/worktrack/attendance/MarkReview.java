package kz.worktrack.attendance;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

import kz.worktrack.auth.AppUser;

/** Final decision of an administrator about a NEEDS_REVIEW mark (FR-20); it is never changed. */
@Entity
public class MarkReview {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private AttendanceRecord attendanceRecord;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private AppUser reviewer;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ReviewDecision decision;

	private String comment;

	private Instant countedFrom;

	@Column(nullable = false)
	private Instant decidedAt;

	protected MarkReview() {
	}

	MarkReview(AttendanceRecord attendanceRecord, AppUser reviewer, ReviewDecision decision, String comment,
			Instant countedFrom, Instant decidedAt) {
		this.attendanceRecord = attendanceRecord;
		this.reviewer = reviewer;
		this.decision = decision;
		this.comment = comment;
		this.countedFrom = countedFrom;
		this.decidedAt = decidedAt;
	}

	public Long getId() {
		return id;
	}

	public AttendanceRecord getAttendanceRecord() {
		return attendanceRecord;
	}

	public AppUser getReviewer() {
		return reviewer;
	}

	public ReviewDecision getDecision() {
		return decision;
	}

	public String getComment() {
		return comment;
	}

	public Instant getCountedFrom() {
		return countedFrom;
	}

	public Instant getDecidedAt() {
		return decidedAt;
	}

}
