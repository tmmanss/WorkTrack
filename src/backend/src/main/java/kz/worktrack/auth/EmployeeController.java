package kz.worktrack.auth;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/employees")
class EmployeeController {

	private final EmployeeService employees;

	EmployeeController(EmployeeService employees) {
		this.employees = employees;
	}

	@GetMapping
	List<EmployeeResponse> list(@AuthenticationPrincipal Jwt token) {
		return employees.list(CurrentUser.of(token).organizationId());
	}

	@GetMapping("/{id}")
	EmployeeResponse get(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return employees.get(CurrentUser.of(token).organizationId(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	EmployeeResponse create(@AuthenticationPrincipal Jwt token, @Valid @RequestBody EmployeeCreateRequest request) {
		return employees.create(CurrentUser.of(token).organizationId(), request);
	}

	@PutMapping("/{id}")
	EmployeeResponse update(@AuthenticationPrincipal Jwt token, @PathVariable Long id,
			@Valid @RequestBody EmployeeUpdateRequest request) {
		return employees.update(CurrentUser.of(token).organizationId(), id, request);
	}

	@PostMapping("/{id}/deactivate")
	EmployeeResponse deactivate(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return employees.setActive(CurrentUser.of(token).organizationId(), id, false);
	}

	@PostMapping("/{id}/activate")
	EmployeeResponse activate(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return employees.setActive(CurrentUser.of(token).organizationId(), id, true);
	}

	@PutMapping("/{id}/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void resetPassword(@AuthenticationPrincipal Jwt token, @PathVariable Long id,
			@Valid @RequestBody PasswordRequest request) {
		employees.resetPassword(CurrentUser.of(token).organizationId(), id, request.password());
	}

	@PutMapping("/{id}/workplaces")
	EmployeeResponse assignWorkplaces(@AuthenticationPrincipal Jwt token, @PathVariable Long id,
			@Valid @RequestBody WorkplaceAssignmentRequest request) {
		return employees.assignWorkplaces(CurrentUser.of(token).organizationId(), id, request.workplaceIds());
	}

	@PutMapping("/{id}/schedule")
	EmployeeResponse assignSchedule(@AuthenticationPrincipal Jwt token, @PathVariable Long id,
			@Valid @RequestBody ScheduleAssignmentRequest request) {
		return employees.assignSchedule(CurrentUser.of(token).organizationId(), id, request.scheduleId());
	}

}
