package kz.worktrack.auth;

import kz.worktrack.schedule.WorkScheduleResponse;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
class ProfileController {

	private final ProfileService profiles;

	ProfileController(ProfileService profiles) {
		this.profiles = profiles;
	}

	@GetMapping
	ProfileResponse profile(@AuthenticationPrincipal Jwt token) {
		return profiles.profile(CurrentUser.of(token).id());
	}

	@GetMapping("/schedule")
	WorkScheduleResponse schedule(@AuthenticationPrincipal Jwt token) {
		return profiles.schedule(CurrentUser.of(token).id());
	}

}
