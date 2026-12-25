package kz.worktrack.schedule;

import java.util.List;

import jakarta.validation.Valid;

import kz.worktrack.auth.CurrentUser;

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
@RequestMapping("/api/admin/schedules")
class WorkScheduleController {

	private final WorkScheduleService schedules;

	WorkScheduleController(WorkScheduleService schedules) {
		this.schedules = schedules;
	}

	@GetMapping
	List<WorkScheduleResponse> list(@AuthenticationPrincipal Jwt token) {
		return schedules.list(CurrentUser.of(token).organizationId());
	}

	@GetMapping("/{id}")
	WorkScheduleResponse get(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return schedules.get(CurrentUser.of(token).organizationId(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	WorkScheduleResponse create(@AuthenticationPrincipal Jwt token,
			@Valid @RequestBody WorkScheduleRequest request) {
		return schedules.create(CurrentUser.of(token).organizationId(), request);
	}

	@PutMapping("/{id}")
	WorkScheduleResponse update(@AuthenticationPrincipal Jwt token, @PathVariable Long id,
			@Valid @RequestBody WorkScheduleRequest request) {
		return schedules.update(CurrentUser.of(token).organizationId(), id, request);
	}

}
