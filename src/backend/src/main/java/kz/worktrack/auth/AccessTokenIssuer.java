package kz.worktrack.auth;

import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Issues short-lived access JWTs with user ID, organization ID and role (ADR-9). */
@Component
class AccessTokenIssuer {

	static final String ORGANIZATION_CLAIM = "org";

	static final String ROLE_CLAIM = "role";

	private final JwtEncoder encoder;

	private final AuthProperties properties;

	AccessTokenIssuer(JwtEncoder encoder, AuthProperties properties) {
		this.encoder = encoder;
		this.properties = properties;
	}

	String issue(AppUser user, Instant now) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(user.getId().toString())
			.claim(ORGANIZATION_CLAIM, user.getOrganization().getId())
			.claim(ROLE_CLAIM, user.getRole().name())
			.issuedAt(now)
			.expiresAt(now.plus(properties.accessTokenLifetime()))
			.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

}
