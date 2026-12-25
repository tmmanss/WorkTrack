package kz.worktrack.schedule;

import java.time.LocalTime;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Schedule data (FR-09). Days are ISO numbers, 1 = Monday; times are local to the organization, HH:mm. */
record WorkScheduleRequest(@NotBlank @Size(max = 200) String name,
		@NotEmpty Set<@NotNull @Min(1) @Max(7) Integer> workingDays,
		@NotNull @JsonFormat(pattern = "HH:mm") LocalTime startTime,
		@NotNull @JsonFormat(pattern = "HH:mm") LocalTime endTime, @NotNull @PositiveOrZero Integer breakMinutes) {
}
