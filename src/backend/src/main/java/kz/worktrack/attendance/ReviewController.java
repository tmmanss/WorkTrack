package kz.worktrack.attendance;

import java.util.List;

import jakarta.validation.Valid;

import kz.worktrack.auth.CurrentUser;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reviews")
class ReviewController {

	private final ReviewService reviews;

	ReviewController(ReviewService reviews) {
		this.reviews = reviews;
	}

	/** Marks that wait for a decision, oldest first. */
	@GetMapping
	List<PendingReviewResponse> pending(@AuthenticationPrincipal Jwt token) {
		return reviews.pending(CurrentUser.of(token).organizationId());
	}

	@PostMapping("/{markId}/approve")
	ReviewResponse approve(@AuthenticationPrincipal Jwt token, @PathVariable Long markId,
			@Valid @RequestBody ApproveRequest request) {
		return reviews.approve(CurrentUser.of(token), markId, request);
	}

	@PostMapping("/{markId}/reject")
	ReviewResponse reject(@AuthenticationPrincipal Jwt token, @PathVariable Long markId,
			@Valid @RequestBody RejectRequest request) {
		return reviews.reject(CurrentUser.of(token), markId, request);
	}

}
