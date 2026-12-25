package kz.worktrack.attendance;

import java.time.Instant;
import java.util.Optional;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import kz.worktrack.auth.AppUser;
import kz.worktrack.timecalc.ShiftPlan;
import kz.worktrack.workplace.Workplace;

/** Work session; open while {@code endedAt} is null. */
@Entity
public class WorkSession {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private AppUser user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Workplace workplace;

	@Column(nullable = false)
	private Instant startedAt;

	private Instant endedAt;

	/** Planned shift copied at check-in, all null without a plan (ADR-16). */
	private Instant shiftStart;

	private Instant shiftEnd;

	private Integer breakMinutes;

	private Integer gracePeriodMinutes;

	/** False after a rejected check-in without a confirmed start (ADR-19). */
	@Column(nullable = false)
	private boolean counted = true;

	protected WorkSession() {
	}

	WorkSession(AppUser user, Workplace workplace, Instant startedAt, Optional<ShiftPlan> shiftPlan) {
		this.user = user;
		this.workplace = workplace;
		this.startedAt = startedAt;
		shiftPlan.ifPresent(plan -> {
			this.shiftStart = plan.start();
			this.shiftEnd = plan.end();
			this.breakMinutes = plan.breakMinutes();
			this.gracePeriodMinutes = plan.gracePeriodMinutes();
		});
	}

	/** Null when the employee had no schedule or the day was not a working day. */
	ShiftPlan getShiftPlan() {
		return shiftStart == null ? null : new ShiftPlan(shiftStart, shiftEnd, breakMinutes, gracePeriodMinutes);
	}

	void close(Instant endedAt) {
		this.endedAt = endedAt;
	}

	/** Start of work confirmed by an administrator; the mark keeps its original time. */
	void startFrom(Instant confirmedStart) {
		this.startedAt = confirmedStart;
	}

	/** The time is not counted. An open session is closed, so the employee can check in again. */
	void exclude(Instant now) {
		this.counted = false;
		if (endedAt == null) {
			this.endedAt = now;
		}
	}

	public boolean isCounted() {
		return counted;
	}

	public Long getId() {
		return id;
	}

	public AppUser getUser() {
		return user;
	}

	public Workplace getWorkplace() {
		return workplace;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

}
