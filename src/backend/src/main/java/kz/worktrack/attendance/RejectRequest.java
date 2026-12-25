package kz.worktrack.attendance;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code countedFrom} is only for a check-in: the start of work that the administrator confirms instead of the
 * rejected mark. Without it the session is not counted (ADR-19).
 */
record RejectRequest(@NotBlank @Size(max = 500) String comment, Instant countedFrom) {
}
