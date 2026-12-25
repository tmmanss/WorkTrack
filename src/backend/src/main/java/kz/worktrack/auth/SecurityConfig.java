package kz.worktrack.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Access rules (FR-02, NFR-02): closed by default, {@code /api/admin/**} only for administrators,
 * {@code /api/attendance/**} only for employees.
 */
@Configuration
@EnableConfigurationProperties(AuthProperties.class)
class SecurityConfig {

	private static final int MIN_SECRET_BYTES = 32;

	/**
	 * Public endpoints; API documentation answers 404 unless it is enabled.
	 * Bearer tokens are not read here, so an expired one does not block refresh.
	 */
	@Bean
	@Order(1)
	SecurityFilterChain publicEndpoints(HttpSecurity http) throws Exception {
		return stateless(http)
			.securityMatcher("/api/auth/login", "/api/auth/refresh", "/api/auth/logout", "/actuator/health",
					"/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
			.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
			.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain protectedEndpoints(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
		return stateless(http)
			.authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers("/api/admin/**")
				.hasRole(Role.ADMINISTRATOR.name())
				.requestMatchers("/api/attendance/**")
				.hasRole(Role.EMPLOYEE.name())
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer(server -> server
				.jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
				.authenticationEntryPoint((request, response, ex) -> errors.resolveException(request, response, null, ex))
				.accessDeniedHandler((request, response, ex) -> errors.resolveException(request, response, null, ex)))
			.build();
	}

	/** No cookies or server sessions are used, so CSRF protection is not needed. */
	private static HttpSecurity stateless(HttpSecurity http) throws Exception {
		return http.csrf(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
	}

	private static JwtAuthenticationConverter roleConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName(AccessTokenIssuer.ROLE_CLAIM);
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	JwtEncoder jwtEncoder(AuthProperties properties) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey(properties.jwtSecret())));
	}

	@Bean
	JwtDecoder jwtDecoder(AuthProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey(properties.jwtSecret()))
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		// The same server issues and checks tokens, so no clock skew is allowed.
		decoder.setJwtValidator(new JwtTimestampValidator(Duration.ZERO));
		return decoder;
	}

	/** Refuses to start with a missing, short or placeholder secret. The value is never printed. */
	static SecretKey secretKey(String secret) {
		byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < MIN_SECRET_BYTES || secret.startsWith("change_me")) {
			throw new IllegalStateException(
					"JWT_SECRET must be a random value of at least " + MIN_SECRET_BYTES + " bytes (see README)");
		}
		return new SecretKeySpec(bytes, "HmacSHA256");
	}

}
