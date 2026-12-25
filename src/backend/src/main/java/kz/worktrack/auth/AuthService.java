package kz.worktrack.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login, refresh and logout (ADR-9, ADR-13).
 * A used refresh token stays in the database as revoked; if it is presented again, it may be stolen,
 * so all refresh tokens of the user are deleted.
 */
@Service
public class AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private static final int REFRESH_TOKEN_BYTES = 32;

	private final AppUserRepository users;

	private final RefreshTokenRepository refreshTokens;

	private final PasswordEncoder passwordEncoder;

	private final AccessTokenIssuer accessTokens;

	private final AuthProperties properties;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	/** Compared when the email is unknown, so that response time does not reveal existing accounts. */
	private final String unknownUserHash;

	AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
			AccessTokenIssuer accessTokens, AuthProperties properties, Clock clock) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.passwordEncoder = passwordEncoder;
		this.accessTokens = accessTokens;
		this.properties = properties;
		this.clock = clock;
		this.unknownUserHash = passwordEncoder.encode(randomToken());
	}

	@Transactional
	public TokenResponse login(String email, String password) {
		Optional<AppUser> found = users.findByEmail(email.strip());
		boolean passwordMatches = passwordEncoder.matches(password,
				found.map(AppUser::getPasswordHash).orElse(unknownUserHash));
		AppUser user = found.filter(AppUser::isActive)
			.filter(candidate -> passwordMatches)
			.orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

		Instant now = clock.instant();
		refreshTokens.deleteExpired(user.getId(), now);
		return issueTokens(user, now);
	}

	/** The deletion after a reuse must be committed although the request itself fails. */
	@Transactional(noRollbackFor = BadCredentialsException.class)
	public TokenResponse refresh(String token) {
		RefreshToken current = lockAndFind(token).orElseThrow(AuthService::invalidRefreshToken);
		AppUser user = current.getUser();
		Instant now = clock.instant();
		if (current.getRevokedAt() != null) {
			deleteAllAfterReuse(user);
			throw invalidRefreshToken();
		}
		if (!user.isActive() || !current.getExpiresAt().isAfter(now)) {
			throw invalidRefreshToken();
		}
		current.revoke(now);
		return issueTokens(user, now);
	}

	/** Unknown tokens are ignored: the session is already closed. */
	@Transactional
	public void logout(String token) {
		lockAndFind(token).ifPresent(current -> {
			if (current.getRevokedAt() != null) {
				deleteAllAfterReuse(current.getUser());
			}
			else {
				refreshTokens.delete(current);
			}
		});
	}

	/** Locks the user first: parallel requests with tokens of one user are processed one by one. */
	private Optional<RefreshToken> lockAndFind(String token) {
		String hash = hash(token);
		return refreshTokens.findUserIdByTokenHash(hash)
			.flatMap(users::findByIdForUpdate)
			.flatMap(user -> refreshTokens.findByTokenHash(hash));
	}

	private void deleteAllAfterReuse(AppUser user) {
		log.warn("Revoked refresh token was used again, all sessions of user {} are closed", user.getId());
		refreshTokens.deleteAllOfUser(user.getId());
	}

	private TokenResponse issueTokens(AppUser user, Instant now) {
		String refreshToken = randomToken();
		refreshTokens.save(new RefreshToken(user, hash(refreshToken), now, now.plus(properties.refreshTokenLifetime())));
		return new TokenResponse(accessTokens.issue(user, now), refreshToken, "Bearer",
				properties.accessTokenLifetime().toSeconds());
	}

	private String randomToken() {
		byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** Plain SHA-256 is enough: the token is a random 256-bit value, not a password. */
	private static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static BadCredentialsException invalidRefreshToken() {
		return new BadCredentialsException("Invalid refresh token");
	}

}
