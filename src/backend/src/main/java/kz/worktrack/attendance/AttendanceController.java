package kz.worktrack.attendance;

import jakarta.validation.Valid;

import kz.worktrack.auth.CurrentUser;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/attendance")
class AttendanceController {

	private final AttendanceService attendance;

	AttendanceController(AttendanceService attendance) {
		this.attendance = attendance;
	}

	@PostMapping("/check-in")
	MarkResponse checkIn(@AuthenticationPrincipal Jwt token, @Valid @RequestBody MarkRequest request) {
		return attendance.checkIn(CurrentUser.of(token).id(), request);
	}

	@PostMapping("/check-out")
	MarkResponse checkOut(@AuthenticationPrincipal Jwt token, @Valid @RequestBody MarkRequest request) {
		return attendance.checkOut(CurrentUser.of(token).id(), request);
	}

	@GetMapping("/current")
	CurrentAttendanceResponse current(@AuthenticationPrincipal Jwt token) {
		return attendance.current(CurrentUser.of(token).id());
	}

}
