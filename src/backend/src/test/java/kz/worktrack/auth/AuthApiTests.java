package kz.worktrack.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

import kz.worktrack.TestcontainersConfiguration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Login, refresh, logout and role checks over HTTP (IT-01 to IT-03). */
@Import({ TestcontainersConfiguration.class, AuthApiTests.ProbeController.class })
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AuthApiTests {

	private static final String ADMIN = "admin@test.example";

	private static final String EMPLOYEE = "employee@test.example";

	private static final String PASSWORD = UUID.randomUUID().toString();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtDecoder jwtDecoder;

	/** Stands in for real endpoints, which appear in later tasks. */
	@RestController
	static class ProbeController {

		@GetMapping("/api/admin/probe")
		String admin() {
			return "admin";
		}

		@GetMapping("/api/probe")
		String anyUser() {
			return "user";
		}

		@GetMapping("/api/probe/failure")
		String failure() {
			throw new IllegalStateException("internal details");
		}

	}

	@BeforeEach
	void createUsers() {
		jdbc.update("delete from refresh_token");
		jdbc.update("delete from app_user");
		jdbc.update("delete from organization");
		jdbc.update("insert into organization (name) values ('Test')");
		String hash = passwordEncoder.encode(PASSWORD);
		insertUser(ADMIN, hash, Role.ADMINISTRATOR);
		insertUser(EMPLOYEE, hash, Role.EMPLOYEE);
	}

	private void insertUser(String email, String hash, Role role) {
		jdbc.update("""
				insert into app_user (organization_id, email, password_hash, full_name, role)
				select id, ?, ?, 'Test User', ? from organization""", email, hash, role.name());
	}

	// Login

	@Test
	void loginReturnsTokensWithUserOrganizationAndRole() throws Exception {
		Tokens tokens = login(EMPLOYEE);

		Jwt jwt = jwtDecoder.decode(tokens.access());
		assertThat(jwt.getSubject()).isEqualTo(userId(EMPLOYEE).toString());
		assertThat(jwt.<Long>getClaim("org"))
			.isEqualTo(jdbc.queryForObject("select id from organization", Long.class));
		assertThat(jwt.getClaimAsString("role")).isEqualTo("EMPLOYEE");
		assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
	}

	@Test
	void loginIgnoresEmailCaseAndSpaces() throws Exception {
		postLogin(" Employee@TEST.example ", PASSWORD).andExpect(status().isOk());
	}

	@Test
	void refreshTokenIsStoredOnlyAsHashFor14Days() throws Exception {
		Tokens tokens = login(EMPLOYEE);

		String hash = jdbc.queryForObject("select token_hash from refresh_token", String.class);
		assertThat(hash).hasSize(64).doesNotContain(tokens.refresh());
		assertThat(jdbc.queryForObject(
				"select expires_at = created_at + interval '336 hours' from refresh_token", Boolean.class))
			.isTrue();
	}

	@Test
	void wrongPasswordUnknownEmailAndDeactivatedUserGetTheSame401() throws Exception {
		String wrongPassword = body(postLogin(EMPLOYEE, "wrong").andExpect(status().isUnauthorized()));
		String unknownEmail = body(postLogin("nobody@test.example", PASSWORD).andExpect(status().isUnauthorized()));
		deactivate(EMPLOYEE);
		String deactivated = body(postLogin(EMPLOYEE, PASSWORD).andExpect(status().isUnauthorized()));

		assertThat(unknownEmail).isEqualTo(wrongPassword);
		assertThat(deactivated).isEqualTo(wrongPassword);
	}

	@Test
	void invalidLoginBodyReturns400WithFieldErrors() throws Exception {
		postLogin("", PASSWORD).andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors.email").exists())
			.andExpect(content().string(not(containsString(PASSWORD))));
	}

	@Test
	void malformedJsonReturns400() throws Exception {
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	// Access rules

	@ParameterizedTest
	@ValueSource(strings = { "/api/probe", "/api/admin/probe", "/api/unknown", "/actuator/info" })
	void requestWithoutTokenReturns401(String path) throws Exception {
		mvc.perform(get(path))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(401));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/v3/api-docs", "/swagger-ui/index.html" })
	void apiDocumentationIsOffByDefault(String path) throws Exception {
		mvc.perform(get(path)).andExpect(status().isNotFound());
	}

	@Test
	void healthIsPublic() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

	@Test
	void employeeGets403OnAdminEndpoint() throws Exception {
		String token = login(EMPLOYEE).access();

		getWith(token, "/api/probe").andExpect(status().isOk());
		getWith(token, "/api/admin/probe").andExpect(status().isForbidden())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(403));
	}

	@Test
	void administratorCanUseAdminEndpoint() throws Exception {
		getWith(login(ADMIN).access(), "/api/admin/probe").andExpect(status().isOk());
	}

	@Test
	void expiredAccessTokenReturns401() throws Exception {
		getWith(accessToken(jwtEncoder, Instant.now().plusSeconds(60)), "/api/admin/probe").andExpect(status().isOk());
		getWith(accessToken(jwtEncoder, Instant.now().minusSeconds(1)), "/api/admin/probe")
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void accessTokenSignedWithAnotherKeyReturns401() throws Exception {
		JwtEncoder foreign = new NimbusJwtEncoder(
				new ImmutableSecret<>(SecurityConfig.secretKey(UUID.randomUUID().toString())));

		getWith(accessToken(foreign, Instant.now().plusSeconds(60)), "/api/admin/probe")
			.andExpect(status().isUnauthorized());
	}

	@Test
	void unexpectedErrorReturns500WithoutDetails() throws Exception {
		getWith(login(EMPLOYEE).access(), "/api/probe/failure").andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.detail").value("Internal server error"));
	}

	// Refresh

	@Test
	void refreshRotatesTheToken() throws Exception {
		Tokens first = login(EMPLOYEE);
		Tokens second = tokens(refresh(first.refresh()).andExpect(status().isOk()));

		assertThat(second.refresh()).isNotEqualTo(first.refresh());
		getWith(second.access(), "/api/probe").andExpect(status().isOk());
		refresh(second.refresh()).andExpect(status().isOk());
	}

	@Test
	void refreshWorksWithExpiredAccessTokenInHeader() throws Exception {
		String refreshToken = login(EMPLOYEE).refresh();

		mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
			.header(HttpHeaders.AUTHORIZATION,
					"Bearer " + accessToken(jwtEncoder, Instant.now().minusSeconds(1)))
			.content("{\"refreshToken\":\"" + refreshToken + "\"}")).andExpect(status().isOk());
	}

	@Test
	void reuseOfRotatedTokenClosesAllSessionsOfThatUserOnly() throws Exception {
		Tokens stolen = login(EMPLOYEE);
		Tokens otherDevice = login(EMPLOYEE);
		Tokens admin = login(ADMIN);
		Tokens rotated = tokens(refresh(stolen.refresh()));

		refresh(stolen.refresh()).andExpect(status().isUnauthorized());

		refresh(rotated.refresh()).andExpect(status().isUnauthorized());
		refresh(otherDevice.refresh()).andExpect(status().isUnauthorized());
		refresh(admin.refresh()).andExpect(status().isOk());
	}

	@Test
	void oldTokensDoNotCloseSessionsOpenedAfterTheReuse() throws Exception {
		Tokens stolen = login(EMPLOYEE);
		refresh(stolen.refresh()).andExpect(status().isOk());
		refresh(stolen.refresh()).andExpect(status().isUnauthorized());
		Tokens newLogin = login(EMPLOYEE);

		refresh(stolen.refresh()).andExpect(status().isUnauthorized());

		refresh(newLogin.refresh()).andExpect(status().isOk());
	}

	@Test
	void parallelRefreshSucceedsOnlyOnce() throws Exception {
		String token = login(EMPLOYEE).refresh();
		CyclicBarrier start = new CyclicBarrier(2);
		Callable<Integer> attempt = () -> {
			start.await();
			return refresh(token).andReturn().getResponse().getStatus();
		};

		try (var executor = Executors.newFixedThreadPool(2)) {
			List<Future<Integer>> results = executor.invokeAll(List.of(attempt, attempt));
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 401);
		}
	}

	@Test
	void refreshIsRefusedForDeactivatedUser() throws Exception {
		Tokens tokens = login(EMPLOYEE);
		deactivate(EMPLOYEE);

		refresh(tokens.refresh()).andExpect(status().isUnauthorized());
	}

	@Test
	void expiredAndUnknownRefreshTokensAreRefused() throws Exception {
		Tokens tokens = login(EMPLOYEE);
		jdbc.update("update refresh_token set created_at = now() - interval '15 days', expires_at = now()");

		refresh(tokens.refresh()).andExpect(status().isUnauthorized());
		refresh("unknown").andExpect(status().isUnauthorized());
	}

	// Logout

	@Test
	void logoutRevokesOnlyThisSessionAndCanBeRepeated() throws Exception {
		Tokens phone = login(EMPLOYEE);
		Tokens browser = login(EMPLOYEE);

		logout(phone.refresh()).andExpect(status().isNoContent());
		logout(phone.refresh()).andExpect(status().isNoContent());

		refresh(phone.refresh()).andExpect(status().isUnauthorized());
		refresh(browser.refresh()).andExpect(status().isOk());
	}

	private record Tokens(String access, String refresh) {
	}

	private Tokens login(String email) throws Exception {
		return tokens(postLogin(email, PASSWORD).andExpect(status().isOk()));
	}

	private ResultActions postLogin(String email, String password) throws Exception {
		return postJson("/api/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
	}

	private ResultActions refresh(String token) throws Exception {
		return postJson("/api/auth/refresh", "{\"refreshToken\":\"%s\"}".formatted(token));
	}

	private ResultActions logout(String token) throws Exception {
		return postJson("/api/auth/logout", "{\"refreshToken\":\"%s\"}".formatted(token));
	}

	private ResultActions postJson(String path, String json) throws Exception {
		return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions getWith(String accessToken, String path) throws Exception {
		return mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	private static Tokens tokens(ResultActions result) throws Exception {
		String json = body(result);
		return new Tokens(JsonPath.read(json, "$.accessToken"), JsonPath.read(json, "$.refreshToken"));
	}

	private static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	private static String accessToken(JwtEncoder encoder, Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject("1")
			.claim("role", "ADMINISTRATOR")
			.issuedAt(expiresAt.minusSeconds(900))
			.expiresAt(expiresAt)
			.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

	private Long userId(String email) {
		return jdbc.queryForObject("select id from app_user where email = ?", Long.class, email);
	}

	private void deactivate(String email) {
		jdbc.update("update app_user set active = false where email = ?", email);
	}

}
