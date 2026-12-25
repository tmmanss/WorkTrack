package kz.worktrack.attendance;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import kz.worktrack.auth.AppUser;
import kz.worktrack.workplace.Workplace;

/** Check-in or check-out mark with its validation result (FR-18). */
@Entity
public class AttendanceRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private AppUser user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Workplace workplace;

	@ManyToOne(fetch = FetchType.LAZY)
	private WorkSession workSession;

	@Column(nullable = false)
	private UUID clientRequestId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MarkType type;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MarkStatus status;

	@Column(nullable = false)
	private double latitude;

	@Column(nullable = false)
	private double longitude;

	@Column(nullable = false)
	private double accuracyMeters;

	@Column(nullable = false)
	private double distanceMeters;

	@Column(nullable = false)
	private Instant recordedAt;

	protected AttendanceRecord() {
	}

	AttendanceRecord(AppUser user, Workplace workplace, WorkSession workSession, UUID clientRequestId, MarkType type,
			MarkStatus status, double latitude, double longitude, double accuracyMeters, double distanceMeters,
			Instant recordedAt) {
		this.user = user;
		this.workplace = workplace;
		this.workSession = workSession;
		this.clientRequestId = clientRequestId;
		this.type = type;
		this.status = status;
		this.latitude = latitude;
		this.longitude = longitude;
		this.accuracyMeters = accuracyMeters;
		this.distanceMeters = distanceMeters;
		this.recordedAt = recordedAt;
	}

	/** The only change of a saved mark: the decision about a NEEDS_REVIEW mark (FR-20). */
	void resolve(MarkStatus decided) {
		this.status = decided;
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

	public WorkSession getWorkSession() {
		return workSession;
	}

	public UUID getClientRequestId() {
		return clientRequestId;
	}

	public MarkType getType() {
		return type;
	}

	public MarkStatus getStatus() {
		return status;
	}

	public double getLatitude() {
		return latitude;
	}

	public double getLongitude() {
		return longitude;
	}

	public double getAccuracyMeters() {
		return accuracyMeters;
	}

	public double getDistanceMeters() {
		return distanceMeters;
	}

	public Instant getRecordedAt() {
		return recordedAt;
	}

}
