package kz.worktrack.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record PasswordRequest(@NotBlank @Size(min = 8, max = 72) String password) {

	/** Keeps the password out of logs. */
	@Override
	public String toString() {
		return "PasswordRequest[]";
	}

}
