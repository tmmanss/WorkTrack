package kz.worktrack.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/** The caller, taken only from the verified access token and never from request data. */
public record CurrentUser(Long id, Long organizationId) {

	public static CurrentUser of(Jwt token) {
		Number organizationId = token.getClaim(AccessTokenIssuer.ORGANIZATION_CLAIM);
		return new CurrentUser(Long.valueOf(token.getSubject()), organizationId.longValue());
	}

}
