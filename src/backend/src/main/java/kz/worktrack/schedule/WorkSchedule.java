package kz.worktrack.schedule;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Set;
import java.util.TreeSet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import kz.worktrack.common.InvalidInputException;
import kz.worktrack.organization.Organization;

/** Work schedule; times are local to the organization time zone, days are ISO numbers (1 = Monday). */
@Entity
public class WorkSchedule {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Organization organization;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private short[] workingDays;

	@Column(nullable = false)
	private LocalTime startTime;

	@Column(nullable = false)
	private LocalTime endTime;

	@Column(nullable = false)
	private int breakMinutes;

	@Column(nullable = false)
	private Instant createdAt;

	protected WorkSchedule() {
	}

	WorkSchedule(Organization organization, Instant createdAt) {
		this.organization = organization;
		this.createdAt = createdAt;
	}

	/** Shifts across midnight are not supported (ADR-12). */
	void update(String name, Set<Integer> workingDays, LocalTime startTime, LocalTime endTime, int breakMinutes) {
		if (!endTime.isAfter(startTime)) {
			throw new InvalidInputException("endTime", "must be later than startTime");
		}
		if (breakMinutes >= Duration.between(startTime, endTime).toMinutes()) {
			throw new InvalidInputException("breakMinutes", "must be shorter than the shift");
		}
		this.name = name;
		this.workingDays = toSortedArray(workingDays);
		this.startTime = startTime;
		this.endTime = endTime;
		this.breakMinutes = breakMinutes;
	}

	private static short[] toSortedArray(Set<Integer> days) {
		short[] result = new short[days.size()];
		int index = 0;
		for (int day : new TreeSet<>(days)) {
			result[index++] = (short) day;
		}
		return result;
	}

	public Long getId() {
		return id;
	}

	public Organization getOrganization() {
		return organization;
	}

	public String getName() {
		return name;
	}

	public short[] getWorkingDays() {
		return workingDays;
	}

	public LocalTime getStartTime() {
		return startTime;
	}

	public LocalTime getEndTime() {
		return endTime;
	}

	public int getBreakMinutes() {
		return breakMinutes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
