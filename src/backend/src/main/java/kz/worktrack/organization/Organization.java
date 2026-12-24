package kz.worktrack.organization;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Organization with its attendance settings (FR-03, FR-25). */
@Entity
public class Organization {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private String timeZone;

	@Column(nullable = false)
	private double gpsAccuracyThresholdMeters;

	@Column(nullable = false)
	private int gracePeriodMinutes;

	@Column(nullable = false)
	private Instant createdAt;

	protected Organization() {
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getTimeZone() {
		return timeZone;
	}

	public double getGpsAccuracyThresholdMeters() {
		return gpsAccuracyThresholdMeters;
	}

	public int getGracePeriodMinutes() {
		return gracePeriodMinutes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
