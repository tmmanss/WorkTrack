package kz.worktrack.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record EmployeeUpdateRequest(@NotBlank @Email @Size(max = 254) String email,
		@NotBlank @Size(max = 200) String fullName) {
}
