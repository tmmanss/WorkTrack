package kz.worktrack.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record RefreshTokenRequest(@NotBlank @Size(max = 200) String refreshToken) {

	/** Keeps the token out of logs. */
	@Override
	public String toString() {
		return "RefreshTokenRequest[]";
	}

}
