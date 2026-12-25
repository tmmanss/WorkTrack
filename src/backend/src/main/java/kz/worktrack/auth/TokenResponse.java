package kz.worktrack.auth;

/** Token pair; {@code expiresIn} is the access token lifetime in seconds. */
public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {

	/** Keeps the tokens out of logs. */
	@Override
	public String toString() {
		return "TokenResponse[]";
	}

}
