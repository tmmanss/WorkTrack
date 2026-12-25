package kz.worktrack.workplace;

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
@RequestMapping("/api/admin/workplaces")
class WorkplaceController {

	private final WorkplaceService workplaces;

	WorkplaceController(WorkplaceService workplaces) {
		this.workplaces = workplaces;
	}

	@GetMapping
	List<WorkplaceResponse> list(@AuthenticationPrincipal Jwt token) {
		return workplaces.list(CurrentUser.of(token).organizationId());
	}

	@GetMapping("/{id}")
	WorkplaceResponse get(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return workplaces.get(CurrentUser.of(token).organizationId(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	WorkplaceResponse create(@AuthenticationPrincipal Jwt token, @Valid @RequestBody WorkplaceRequest request) {
		return workplaces.create(CurrentUser.of(token).organizationId(), request);
	}

	@PutMapping("/{id}")
	WorkplaceResponse update(@AuthenticationPrincipal Jwt token, @PathVariable Long id,
			@Valid @RequestBody WorkplaceRequest request) {
		return workplaces.update(CurrentUser.of(token).organizationId(), id, request);
	}

	@PostMapping("/{id}/deactivate")
	WorkplaceResponse deactivate(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return workplaces.setActive(CurrentUser.of(token).organizationId(), id, false);
	}

	@PostMapping("/{id}/activate")
	WorkplaceResponse activate(@AuthenticationPrincipal Jwt token, @PathVariable Long id) {
		return workplaces.setActive(CurrentUser.of(token).organizationId(), id, true);
	}

}
