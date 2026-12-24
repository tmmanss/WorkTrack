package kz.worktrack.attendance;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import kz.worktrack.auth.AppUser;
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

	protected WorkSession() {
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
