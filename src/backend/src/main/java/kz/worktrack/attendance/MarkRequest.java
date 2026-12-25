package kz.worktrack.attendance;

import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Location reported by the device. The client creates {@code requestId} once per action and repeats it on retry (FR-17).
 * There is no device time on purpose: the server time is used (FR-16).
 */
record MarkRequest(@NotNull UUID requestId, @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
		@NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
		@NotNull @PositiveOrZero @DecimalMax("1000000") Double accuracyMeters) {
}
