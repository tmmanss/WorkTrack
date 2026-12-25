package kz.worktrack.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Token settings (ADR-9); values come from environment variables. */
@ConfigurationProperties("worktrack.auth")
record AuthProperties(String jwtSecret, Duration accessTokenLifetime, Duration refreshTokenLifetime) {
}
