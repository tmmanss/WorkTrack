package kz.worktrack.schedule;

import java.time.Instant;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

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
