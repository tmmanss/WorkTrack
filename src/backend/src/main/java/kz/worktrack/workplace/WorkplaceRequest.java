package kz.worktrack.workplace;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Workplace data (FR-06). The upper radius limit only stops obvious input errors. */
record WorkplaceRequest(@NotBlank @Size(max = 200) String name, @NotBlank @Size(max = 500) String address,
		@NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
		@NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
		@NotNull @Positive @DecimalMax("100000") Double radiusMeters) {
}
