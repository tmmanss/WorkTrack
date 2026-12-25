package kz.worktrack.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record EmployeeCreateRequest(@NotBlank @Email @Size(max = 254) String email,
		@NotBlank @Size(max = 200) String fullName, @NotBlank @Size(min = 8, max = 72) String password) {

	/** Keeps the password out of logs. */
	@Override
	public String toString() {
		return "EmployeeCreateRequest[]";
	}

}
