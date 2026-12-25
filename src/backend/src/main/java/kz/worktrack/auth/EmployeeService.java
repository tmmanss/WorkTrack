package kz.worktrack.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Set;

import kz.worktrack.common.ConflictException;
import kz.worktrack.common.InvalidInputException;
import kz.worktrack.common.NotFoundException;
import kz.worktrack.organization.OrganizationRepository;
import kz.worktrack.schedule.WorkSchedule;
import kz.worktrack.schedule.WorkScheduleRepository;
import kz.worktrack.workplace.Workplace;
import kz.worktrack.workplace.WorkplaceRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Employees of one organization (FR-04, FR-08, FR-10). Administrators are not visible here,
 * so an administrator cannot lock out themselves or another administrator.
 */
@Service
@Transactional
public class EmployeeService {

	/** BCrypt limit; one Cyrillic letter takes 2 bytes. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final AppUserRepository users;

	private final RefreshTokenRepository refreshTokens;

	private final OrganizationRepository organizations;

	private final WorkplaceRepository workplaces;

	private final WorkScheduleRepository schedules;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	EmployeeService(AppUserRepository users, RefreshTokenRepository refreshTokens,
			OrganizationRepository organizations, WorkplaceRepository workplaces, WorkScheduleRepository schedules,
			PasswordEncoder passwordEncoder, Clock clock) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.organizations = organizations;
		this.workplaces = workplaces;
		this.schedules = schedules;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<EmployeeResponse> list(Long organizationId) {
		return users.findEmployees(organizationId).stream().map(EmployeeResponse::of).toList();
	}

	@Transactional(readOnly = true)
	public EmployeeResponse get(Long organizationId, Long id) {
		return users.findEmployee(id, organizationId)
			.map(EmployeeResponse::of)
			.orElseThrow(EmployeeService::notFound);
	}

	EmployeeResponse create(Long organizationId, EmployeeCreateRequest request) {
		String email = request.email().strip();
		if (users.findByEmail(email).isPresent()) {
			throw emailTaken();
		}
		AppUser employee = AppUser.employee(organizations.getReferenceById(organizationId), email,
				request.fullName().strip(), hash(request.password()), clock.instant());
		return EmployeeResponse.of(users.save(employee));
	}

	EmployeeResponse update(Long organizationId, Long id, EmployeeUpdateRequest request) {
		AppUser employee = lock(organizationId, id);
		String email = request.email().strip();
		if (users.findByEmail(email).filter(other -> !other.getId().equals(id)).isPresent()) {
			throw emailTaken();
		}
		employee.update(email, request.fullName().strip());
		return EmployeeResponse.of(employee);
	}

	/** Deactivation closes all sessions; an issued access token still works until it expires (ADR-9). */
	public EmployeeResponse setActive(Long organizationId, Long id, boolean active) {
		AppUser employee = lock(organizationId, id);
		employee.setActive(active);
		if (!active) {
			refreshTokens.deleteAllOfUser(id);
		}
		return EmployeeResponse.of(employee);
	}

	void resetPassword(Long organizationId, Long id, String password) {
		AppUser employee = lock(organizationId, id);
		employee.setPasswordHash(hash(password));
		refreshTokens.deleteAllOfUser(id);
	}

	EmployeeResponse assignWorkplaces(Long organizationId, Long id, Set<Long> workplaceIds) {
		AppUser employee = lock(organizationId, id);
		List<Workplace> found = workplaces.findByIdInAndOrganizationId(workplaceIds, organizationId);
		if (found.size() != workplaceIds.size()) {
			throw new NotFoundException("Workplace not found");
		}
		employee.setWorkplaces(found);
		return EmployeeResponse.of(employee);
	}

	EmployeeResponse assignSchedule(Long organizationId, Long id, Long scheduleId) {
		AppUser employee = lock(organizationId, id);
		WorkSchedule schedule = scheduleId == null ? null
				: schedules.findByIdAndOrganizationId(scheduleId, organizationId)
					.orElseThrow(() -> new NotFoundException("Schedule not found"));
		employee.setWorkSchedule(schedule);
		return EmployeeResponse.of(employee);
	}

	/** The lock keeps a parallel token refresh from opening a session after sessions are closed. */
	private AppUser lock(Long organizationId, Long id) {
		return users.findEmployeeForUpdate(id, organizationId).orElseThrow(EmployeeService::notFound);
	}

	private String hash(String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new InvalidInputException("password", "must be at most " + MAX_PASSWORD_BYTES + " bytes long");
		}
		return passwordEncoder.encode(password);
	}

	private static NotFoundException notFound() {
		return new NotFoundException("Employee not found");
	}

	private static ConflictException emailTaken() {
		return new ConflictException("Email is already in use");
	}

}
