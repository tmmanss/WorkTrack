package kz.worktrack.auth;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;

import kz.worktrack.organization.Organization;
import kz.worktrack.schedule.WorkSchedule;
import kz.worktrack.workplace.Workplace;

/** Employee or administrator account. */
@Entity
public class AppUser {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY)
	private WorkSchedule workSchedule;

	@Column(nullable = false)
	private String email;

	@Column(nullable = false)
	private String passwordHash;

	@Column(nullable = false)
	private String fullName;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Role role;

	@Column(nullable = false)
	private boolean active;

	@Column(nullable = false)
	private Instant createdAt;

	@ManyToMany
	@JoinTable(name = "employee_workplace", joinColumns = @JoinColumn(name = "user_id"),
			inverseJoinColumns = @JoinColumn(name = "workplace_id"))
	private Set<Workplace> workplaces = new HashSet<>();

	protected AppUser() {
	}

	static AppUser employee(Organization organization, String email, String fullName, String passwordHash,
			Instant createdAt) {
		AppUser user = new AppUser();
		user.organization = organization;
		user.role = Role.EMPLOYEE;
		user.active = true;
		user.passwordHash = passwordHash;
		user.createdAt = createdAt;
		user.update(email, fullName);
		return user;
	}

	void update(String email, String fullName) {
		this.email = email;
		this.fullName = fullName;
	}

	void setActive(boolean active) {
		this.active = active;
	}

	void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	void setWorkSchedule(WorkSchedule workSchedule) {
		this.workSchedule = workSchedule;
	}

	void setWorkplaces(Collection<Workplace> workplaces) {
		this.workplaces.retainAll(workplaces);
		this.workplaces.addAll(workplaces);
	}

	public Long getId() {
		return id;
	}

	public Organization getOrganization() {
		return organization;
	}

	public WorkSchedule getWorkSchedule() {
		return workSchedule;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getFullName() {
		return fullName;
	}

	public Role getRole() {
		return role;
	}

	public boolean isActive() {
		return active;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Set<Workplace> getWorkplaces() {
		return workplaces;
	}

}
