package kz.worktrack.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record LoginRequest(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 200) String password) {

	/** Keeps the password out of logs. */
	@Override
	public String toString() {
		return "LoginRequest[]";
	}

}
