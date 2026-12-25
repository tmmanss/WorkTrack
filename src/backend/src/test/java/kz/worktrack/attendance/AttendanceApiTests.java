package kz.worktrack.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import com.jayway.jsonpath.JsonPath;

import kz.worktrack.TestcontainersConfiguration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Check-in and check-out over HTTP (FR-07, FR-08, FR-12 to FR-18, NFR-08). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AttendanceApiTests {

	private static final String PASSWORD = UUID.randomUUID().toString();

	private static final String EMPLOYEE = "employee@test.example";

	/** Office: radius 100 m. 0.001 degrees of latitude is about 111 m. */
	private static final double LAT = 51.09;

	private static final double LON = 71.418;

	private static final double OUTSIDE_LAT = LAT + 0.003;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private String token;

	@BeforeEach
	void createEmployeeWithWorkplace() throws Exception {
		for (String table : List.of("mark_review", "attendance_record", "work_session", "employee_workplace",
				"refresh_token", "app_user", "workplace", "organization")) {
			jdbc.update("delete from " + table);
		}
		jdbc.update("insert into organization (name) values ('Test')");
		insertUser(EMPLOYEE, "EMPLOYEE");
		insertWorkplace("Office", LAT, LON, 100);
		assign("Office");
		token = login(EMPLOYEE);
	}

	// Main scenario

	@Test
	void checkInOpensAndCheckOutClosesTheSession() throws Exception {
		Instant before = Instant.now().minusMillis(1);
		String in = body(mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isOk())
			.andExpect(jsonPath("$.type").value("CHECK_IN"))
			.andExpect(jsonPath("$.status").value("ACCEPTED"))
			.andExpect(jsonPath("$.workplaceName").value("Office")));
		assertThat(Instant.parse(JsonPath.read(in, "$.recordedAt"))).isBetween(before, Instant.now());
		Integer sessionId = JsonPath.read(in, "$.sessionId");
		current().andExpect(jsonPath("$.session.id").value(sessionId))
			.andExpect(jsonPath("$.session.workplaceName").value("Office"))
			.andExpect(jsonPath("$.session.checkInStatus").value("ACCEPTED"));

		mark("check-out", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isOk())
			.andExpect(jsonPath("$.type").value("CHECK_OUT"))
			.andExpect(jsonPath("$.sessionId").value(sessionId));

		current().andExpect(jsonPath("$.session", nullValue()));
		assertThat(count("work_session where ended_at >= started_at")).isEqualTo(1);
		assertThat(jdbc.queryForObject("""
				select s.started_at = i.recorded_at and s.ended_at = o.recorded_at from work_session s
				join attendance_record i on i.work_session_id = s.id and i.type = 'CHECK_IN'
				join attendance_record o on o.work_session_id = s.id and o.type = 'CHECK_OUT'""", Boolean.class))
			.isTrue();
		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isOk());
	}

	@Test
	void allDataOfTheMarkIsStored() throws Exception {
		mark("check-in", UUID.randomUUID(), 51.0905, LON, 12.5);

		assertThat(jdbc.queryForObject("""
				select latitude = 51.0905 and longitude = 71.418 and accuracy_meters = 12.5
				and distance_meters between 55 and 56 and workplace_id is not null and status = 'ACCEPTED'
				from attendance_record""", Boolean.class)).isTrue();
	}

	@ParameterizedTest
	@CsvSource({ "2020-01-01T00:00:00Z", "2099-01-01T00:00:00Z" })
	void deviceTimeIsIgnored(String deviceTime) throws Exception {
		post("check-in", """
				{"requestId":"%s","latitude":51.09,"longitude":71.418,"accuracyMeters":10,
				"recordedAt":"%s","deviceTime":"%s","time":"%s"}""".formatted(UUID.randomUUID(), deviceTime, deviceTime,
				deviceTime))
			.andExpect(status().isOk());

		Instant recorded = jdbc.queryForObject("select recorded_at from attendance_record",
				(rs, row) -> rs.getTimestamp(1).toInstant());
		assertThat(Duration.between(recorded, Instant.now()).abs()).isLessThan(Duration.ofMinutes(1));
	}

	// Uncertain and rejected marks

	@Test
	void poorAccuracyNeedsReviewButTheSessionWorks() throws Exception {
		mark("check-in", UUID.randomUUID(), OUTSIDE_LAT, LON, 85).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("NEEDS_REVIEW"))
			.andExpect(jsonPath("$.sessionId").isNumber());
		current().andExpect(jsonPath("$.session.checkInStatus").value("NEEDS_REVIEW"));

		mark("check-out", UUID.randomUUID(), LAT, LON, 85).andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));

		current().andExpect(jsonPath("$.session", nullValue()));
	}

	@Test
	void accuracyThresholdComesFromTheOrganization() throws Exception {
		jdbc.update("update organization set gps_accuracy_threshold_meters = 100");

		mark("check-in", UUID.randomUUID(), LAT, LON, 85).andExpect(jsonPath("$.status").value("ACCEPTED"));
	}

	@Test
	void rejectedCheckInIsStoredWithoutSessionAndCanBeTriedAgain() throws Exception {
		mark("check-in", UUID.randomUUID(), OUTSIDE_LAT, LON, 10).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("REJECTED"))
			.andExpect(jsonPath("$.sessionId", nullValue()));
		assertThat(count("attendance_record")).isEqualTo(1);
		assertThat(count("work_session")).isZero();

		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(jsonPath("$.status").value("ACCEPTED"));
	}

	@Test
	void rejectedCheckOutKeepsTheSessionOpen() throws Exception {
		mark("check-in", UUID.randomUUID(), LAT, LON, 10);

		mark("check-out", UUID.randomUUID(), OUTSIDE_LAT, LON, 10)
			.andExpect(jsonPath("$.status").value("REJECTED"));

		current().andExpect(jsonPath("$.session.id").isNumber());
	}

	// Workplaces

	@Test
	void zoneContainingThePointIsChosenEvenIfAnotherCentreIsCloser() throws Exception {
		insertWorkplace("Kiosk", LAT + 0.0045, LON, 20);
		insertWorkplace("Plant", LAT + 0.0080, LON, 600);
		assign("Kiosk");
		assign("Plant");

		mark("check-in", UUID.randomUUID(), LAT + 0.0040, LON, 10)
			.andExpect(jsonPath("$.workplaceName").value("Plant"))
			.andExpect(jsonPath("$.status").value("ACCEPTED"));
	}

	@Test
	void checkInAtUnassignedWorkplaceIsRejected() throws Exception {
		insertWorkplace("Not assigned", OUTSIDE_LAT, LON, 100);

		mark("check-in", UUID.randomUUID(), OUTSIDE_LAT, LON, 10).andExpect(jsonPath("$.status").value("REJECTED"));
	}

	@Test
	void deactivatedWorkplaceRefusesCheckInButOpenSessionCanBeClosed() throws Exception {
		mark("check-in", UUID.randomUUID(), LAT, LON, 10);
		jdbc.update("update workplace set active = false");

		mark("check-out", UUID.randomUUID(), LAT, LON, 10).andExpect(jsonPath("$.status").value("ACCEPTED"));

		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("No active workplace is assigned"));
	}

	// Duplicates and order

	@Test
	void repeatedRequestReturnsTheSameResultWithoutNewRecord() throws Exception {
		UUID in = UUID.randomUUID();
		UUID out = UUID.randomUUID();
		String firstIn = body(mark("check-in", in, LAT, LON, 10));
		assertThat(body(mark("check-in", in, LAT, LON, 10).andExpect(status().isOk()))).isEqualTo(firstIn);
		String firstOut = body(mark("check-out", out, LAT, LON, 10));
		assertThat(body(mark("check-out", out, LAT, LON, 10).andExpect(status().isOk()))).isEqualTo(firstOut);
		assertThat(body(mark("check-in", in, LAT, LON, 10).andExpect(status().isOk()))).isEqualTo(firstIn);

		assertThat(count("attendance_record")).isEqualTo(2);
		assertThat(count("work_session")).isEqualTo(1);
		current().andExpect(jsonPath("$.session", nullValue()));
	}

	@Test
	void requestIdOfAnotherActionReturns409() throws Exception {
		UUID id = UUID.randomUUID();
		mark("check-in", id, LAT, LON, 10);

		mark("check-out", id, LAT, LON, 10).andExpect(status().isConflict());

		current().andExpect(jsonPath("$.session.id").isNumber());
	}

	@Test
	void wrongOrderReturns409WithClearMessage() throws Exception {
		mark("check-out", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("There is no open work session"));
		mark("check-in", UUID.randomUUID(), LAT, LON, 10);

		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("A work session is already open"));

		assertThat(count("attendance_record")).isEqualTo(1);
	}

	@Test
	void parallelRepeatsCreateOneMark() throws Exception {
		UUID id = UUID.randomUUID();

		assertThat(inParallel(id, id)).containsExactly(200, 200);

		assertThat(count("attendance_record")).isEqualTo(1);
		assertThat(count("work_session")).isEqualTo(1);
	}

	@Test
	void parallelCheckInsOpenOneSession() throws Exception {
		assertThat(inParallel(UUID.randomUUID(), UUID.randomUUID())).containsExactlyInAnyOrder(200, 409);

		assertThat(count("work_session")).isEqualTo(1);
	}

	private List<Integer> inParallel(UUID first, UUID second) throws Exception {
		CyclicBarrier start = new CyclicBarrier(2);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var results = executor.invokeAll(List.of(attempt(start, first), attempt(start, second)));
			return List.of(results.get(0).get(), results.get(1).get());
		}
	}

	private Callable<Integer> attempt(CyclicBarrier start, UUID id) {
		return () -> {
			start.await();
			return mark("check-in", id, LAT, LON, 10).andReturn().getResponse().getStatus();
		};
	}

	// One transaction

	@Test
	void failureWhileSavingTheMarkLeavesNoChangeInTheSession() throws Exception {
		failOnInsert("CHECK_IN", () -> mark("check-in", UUID.randomUUID(), LAT, LON, 10)
			.andExpect(status().isInternalServerError()));
		assertThat(count("work_session")).isZero();

		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isOk());
		failOnInsert("CHECK_OUT", () -> mark("check-out", UUID.randomUUID(), LAT, LON, 10)
			.andExpect(status().isInternalServerError()));
		current().andExpect(jsonPath("$.session.id").isNumber());
	}

	private interface Action {

		void run() throws Exception;

	}

	private void failOnInsert(String type, Action action) throws Exception {
		jdbc.execute("""
				create function fail_insert() returns trigger language plpgsql as
				$$ begin raise exception 'simulated failure'; end $$""");
		jdbc.execute("create trigger fail_insert before insert on attendance_record for each row when (new.type = '"
				+ type + "') execute function fail_insert()");
		try {
			action.run();
		}
		finally {
			jdbc.execute("drop function fail_insert() cascade");
		}
	}

	// Access and validation

	@Test
	void deactivatedEmployeeCannotMarkWithAValidToken() throws Exception {
		jdbc.update("update app_user set active = false");

		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isForbidden());
	}

	@Test
	void administratorAndAnonymousCannotMark() throws Exception {
		insertUser("admin@test.example", "ADMINISTRATOR");
		token = login("admin@test.example");
		mark("check-in", UUID.randomUUID(), LAT, LON, 10).andExpect(status().isForbidden());
		mvc.perform(get("/api/attendance/current")).andExpect(status().isUnauthorized());
	}

	@ParameterizedTest
	@CsvSource({ "requestId, 'null, \"latitude\":51, \"longitude\":71, \"accuracyMeters\":5'",
			"requestId, '\"abc\", \"latitude\":51, \"longitude\":71, \"accuracyMeters\":5'",
			"latitude, '\"%s\", \"latitude\":91, \"longitude\":71, \"accuracyMeters\":5'",
			"longitude, '\"%s\", \"latitude\":51, \"accuracyMeters\":5'",
			"accuracyMeters, '\"%s\", \"latitude\":51, \"longitude\":71'",
			"accuracyMeters, '\"%s\", \"latitude\":51, \"longitude\":71, \"accuracyMeters\":-1'" })
	void invalidMarkReturns400WithField(String field, String rest) throws Exception {
		post("check-in", "{\"requestId\":" + rest.replace("%s", UUID.randomUUID().toString()) + "}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors." + field).isNotEmpty());
	}

	private ResultActions mark(String action, UUID id, double latitude, double longitude, double accuracy)
			throws Exception {
		return post(action, "{\"requestId\":\"" + id + "\",\"latitude\":" + latitude + ",\"longitude\":" + longitude
				+ ",\"accuracyMeters\":" + accuracy + "}");
	}

	private ResultActions post(String action, String json) throws Exception {
		return mvc.perform(MockMvcRequestBuilders.post("/api/attendance/" + action)
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	private ResultActions current() throws Exception {
		return mvc.perform(get("/api/attendance/current").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andExpect(status().isOk());
	}

	private String login(String email) throws Exception {
		return JsonPath.read(body(mvc.perform(MockMvcRequestBuilders.post("/api/auth/login")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))), "$.accessToken");
	}

	private void insertUser(String email, String role) {
		jdbc.update("""
				insert into app_user (organization_id, email, password_hash, full_name, role)
				select id, ?, ?, 'Test User', ? from organization""", email, passwordEncoder.encode(PASSWORD), role);
	}

	private void insertWorkplace(String name, double latitude, double longitude, double radius) {
		jdbc.update("""
				insert into workplace (organization_id, name, address, latitude, longitude, radius_meters)
				select id, ?, 'Address', ?, ?, ? from organization""", name, latitude, longitude, radius);
	}

	private void assign(String workplace) {
		jdbc.update("""
				insert into employee_workplace (user_id, workplace_id)
				select u.id, w.id from app_user u, workplace w where u.email = ? and w.name = ?""", EMPLOYEE,
				workplace);
	}

	private int count(String from) {
		return jdbc.queryForObject("select count(*) from " + from, Integer.class);
	}

	private static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

}
