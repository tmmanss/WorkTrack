package kz.worktrack.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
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
import org.junit.jupiter.params.provider.ValueSource;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Review of NEEDS_REVIEW marks over HTTP (FR-20, ADR-19). Times in the test data are local, UTC+5. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ReviewApiTests {

	private static final String PASSWORD = UUID.randomUUID().toString();

	private static final String REJECT = "{\"comment\":\"Was not at the office\"}";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private String employee;

	private String admin;

	@BeforeEach
	void createUsers() throws Exception {
		for (String table : List.of("mark_review", "attendance_record", "work_session", "employee_workplace",
				"refresh_token", "app_user", "work_schedule", "workplace", "organization")) {
			jdbc.update("delete from " + table);
		}
		createOrganization("one");
		employee = login("employee@one.example");
		admin = login("admin@one.example");
	}

	@Test
	void listShowsOnlyPendingMarksOfTheOwnOrganizationOldestFirst() throws Exception {
		createOrganization("two");
		long foreign = session("two", "2026-12-21 09:00", "2026-12-21 18:00", "NEEDS_REVIEW", "ACCEPTED");
		session("one", "2026-12-21 09:00", "2026-12-21 18:00", "ACCEPTED", "ACCEPTED");
		session("one", "2026-12-23 09:00", null, "NEEDS_REVIEW", null);
		session("one", "2026-12-22 09:00", "2026-12-22 18:00", "ACCEPTED", "NEEDS_REVIEW");

		pending().andExpect(status().isOk())
			.andExpect(jsonPath("$[*].type", contains("CHECK_OUT", "CHECK_IN")))
			.andExpect(jsonPath("$[0].recordedAt").value("2026-12-22T13:00:00Z"))
			.andExpect(jsonPath("$[0].employeeName").value("Employee one"))
			.andExpect(jsonPath("$[0].workplaceName").value("Office one"))
			.andExpect(jsonPath("$[0].radiusMeters").value(100.0))
			.andExpect(jsonPath("$[0].distanceMeters").value(120.0))
			.andExpect(jsonPath("$[0].accuracyMeters").value(80.0))
			.andExpect(jsonPath("$[0].sessionStartedAt").value("2026-12-22T04:00:00Z"))
			.andExpect(jsonPath("$[1].sessionEndedAt", nullValue()));
		decide(mark(foreign, "CHECK_IN"), "approve", "{}").andExpect(status().isNotFound());
		decide(mark(foreign, "CHECK_IN"), "reject", REJECT).andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("select count(*) from mark_review", Integer.class)).isZero();
	}

	@Test
	void approvalKeepsTheTimeAndSavesTheDecision() throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", "2026-12-21 18:00", "NEEDS_REVIEW", "ACCEPTED"), "CHECK_IN");

		decide(id, "approve", "{\"comment\":\"  Confirmed by phone \"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ACCEPTED"))
			.andExpect(jsonPath("$.counted").value(true));

		Map<String, Object> saved = jdbc.queryForMap("""
				select r.decision, r.comment, r.decided_at > now() - interval '1 minute' as recent, u.email
				from mark_review r join app_user u on u.id = r.reviewer_id where r.attendance_record_id = ?""", id);
		assertThat(saved).containsEntry("decision", "APPROVED")
			.containsEntry("comment", "Confirmed by phone")
			.containsEntry("recent", true)
			.containsEntry("email", "admin@one.example");
		pending().andExpect(jsonPath("$", empty()));
		history().andExpect(jsonPath("$.days[0].workedMinutes").value(480))
			.andExpect(jsonPath("$.days[0].needsReview").value(false));
	}

	@Test
	void rejectedCheckOutKeepsTheTime() throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", "2026-12-21 18:00", "ACCEPTED", "NEEDS_REVIEW"),
				"CHECK_OUT");

		decide(id, "reject", REJECT).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("REJECTED"))
			.andExpect(jsonPath("$.counted").value(true));

		history().andExpect(jsonPath("$.days[0].workedMinutes").value(480))
			.andExpect(jsonPath("$.days[0].earlyLeaveMinutes").value(0))
			.andExpect(jsonPath("$.days[0].sessions[0].checkOutStatus").value("REJECTED"));
	}

	@Test
	void rejectedCheckInWithConfirmedStartCountsFromIt() throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", "2026-12-21 18:00", "NEEDS_REVIEW", "ACCEPTED"), "CHECK_IN");

		decide(id, "reject", reject("2026-12-21T09:40:00+05:00")).andExpect(status().isOk())
			.andExpect(jsonPath("$.countedFrom").value("2026-12-21T04:40:00Z"))
			.andExpect(jsonPath("$.counted").value(true));

		history().andExpect(jsonPath("$.days[0].workedMinutes").value(440))
			.andExpect(jsonPath("$.days[0].lateMinutes").value(40))
			.andExpect(jsonPath("$.days[0].sessions[0].checkedInAt").value("2026-12-21T04:00:00Z"))
			.andExpect(jsonPath("$.days[0].sessions[0].startedAt").value("2026-12-21T04:40:00Z"));
	}

	@Test
	void rejectedCheckInWithoutStartIsShownButNotCounted() throws Exception {
		long first = session("one", "2026-12-21 09:00", "2026-12-21 09:30", "NEEDS_REVIEW", "ACCEPTED");
		session("one", "2026-12-21 10:00", "2026-12-21 13:00", "ACCEPTED", "ACCEPTED");

		decide(mark(first, "CHECK_IN"), "reject", REJECT).andExpect(status().isOk())
			.andExpect(jsonPath("$.counted").value(false));

		history().andExpect(jsonPath("$.days[0].workedMinutes").value(180))
			.andExpect(jsonPath("$.days[0].lateMinutes").value(60))
			.andExpect(jsonPath("$.days[0].sessions[*].counted", contains(false, true)));
	}

	@Test
	void dayWithOnlyARejectedCheckInHasNoWorkedTime() throws Exception {
		long id = mark(session("one", "2026-12-21 09:30", "2026-12-21 18:00", "NEEDS_REVIEW", "ACCEPTED"), "CHECK_IN");

		decide(id, "reject", REJECT).andExpect(status().isOk());

		history().andExpect(jsonPath("$.days[0].workedMinutes").value(0))
			.andExpect(jsonPath("$.days[0].lateMinutes").value(0))
			.andExpect(jsonPath("$.days[0].sessions[0].checkInStatus").value("REJECTED"));
	}

	@Test
	void afterARejectedOpenCheckInTheEmployeeChecksInAgain() throws Exception {
		checkIn(80).andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));
		long id = jdbc.queryForObject("select id from attendance_record", Long.class);

		decide(id, "reject", REJECT).andExpect(status().isOk())
			.andExpect(jsonPath("$.sessionEndedAt").isNotEmpty());

		mvc.perform(as(employee, get("/api/attendance/current"))).andExpect(jsonPath("$.session", nullValue()));
		mvc.perform(as(employee, get("/api/attendance/history")))
			.andExpect(jsonPath("$.days[0].sessions[0].endedAt").isNotEmpty())
			.andExpect(jsonPath("$.days[0].sessions[0].checkOutStatus", nullValue()));
		checkIn(10).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
	}

	@Test
	void openSessionWithConfirmedStartStaysOpen() throws Exception {
		checkIn(80).andExpect(status().isOk());
		long id = jdbc.queryForObject("select id from attendance_record", Long.class);
		String start = jdbc.queryForObject("""
				select to_char(recorded_at at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') from attendance_record""",
				String.class);

		decide(id, "reject", reject(start)).andExpect(status().isOk())
			.andExpect(jsonPath("$.sessionEndedAt", nullValue()));

		mvc.perform(as(employee, get("/api/attendance/current")))
			.andExpect(jsonPath("$.session.checkInStatus").value("REJECTED"));
	}

	@ParameterizedTest
	@CsvSource({ "CHECK_IN, 2026-12-21T08:59:59+05:00", "CHECK_IN, 2026-12-22T01:00:01+05:00",
			"CHECK_IN, 2026-12-22T00:30:00+05:00", "CHECK_IN, +1000000000-12-31T23:59:59Z",
			"CHECK_OUT, 2026-12-21T09:40:00+05:00" })
	void impossibleStartReturns400AndChangesNothing(String type, String start) throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", "2026-12-22 01:00", "NEEDS_REVIEW", "NEEDS_REVIEW"), type);

		decide(id, "reject", reject(start)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.countedFrom").isNotEmpty());

		assertThat(statusOf(id)).isEqualTo("NEEDS_REVIEW");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"comment\":\"  \"}" })
	void rejectionNeedsAComment(String body) throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", null, "NEEDS_REVIEW", null), "CHECK_IN");

		decide(id, "reject", body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.comment").isNotEmpty());
	}

	@Test
	void tooLongCommentReturns400() throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", null, "NEEDS_REVIEW", null), "CHECK_IN");
		String body = "{\"comment\":\"" + "x".repeat(501) + "\"}";

		decide(id, "approve", body).andExpect(status().isBadRequest());
		decide(id, "reject", body).andExpect(status().isBadRequest());
	}

	@Test
	void resolvedMarkCannotBeResolvedAgain() throws Exception {
		long session = session("one", "2026-12-21 09:00", "2026-12-21 18:00", "NEEDS_REVIEW", "ACCEPTED");
		long id = mark(session, "CHECK_IN");
		decide(id, "approve", "{}").andExpect(status().isOk());

		decide(id, "reject", REJECT).andExpect(status().isConflict());
		decide(id, "approve", "{}").andExpect(status().isConflict());
		decide(mark(session, "CHECK_OUT"), "reject", REJECT).andExpect(status().isConflict());

		assertThat(statusOf(id)).isEqualTo("ACCEPTED");
	}

	@Test
	void parallelDecisionsSaveOnlyOne() throws Exception {
		long id = mark(session("one", "2026-12-21 09:00", "2026-12-21 18:00", "NEEDS_REVIEW", "ACCEPTED"), "CHECK_IN");
		CyclicBarrier start = new CyclicBarrier(2);

		try (var executor = Executors.newFixedThreadPool(2)) {
			var results = executor
				.invokeAll(List.of(attempt(start, id, "approve", "{}"), attempt(start, id, "reject", REJECT)));
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 409);
		}

		assertThat(jdbc.queryForObject("select count(*) from mark_review", Integer.class)).isEqualTo(1);
	}

	private Callable<Integer> attempt(CyclicBarrier start, long id, String action, String body) {
		return () -> {
			start.await();
			return decide(id, action, body).andReturn().getResponse().getStatus();
		};
	}

	private ResultActions pending() throws Exception {
		return mvc.perform(as(admin, get("/api/admin/reviews")));
	}

	private ResultActions decide(long markId, String action, String body) throws Exception {
		return mvc.perform(as(admin, post("/api/admin/reviews/" + markId + "/" + action))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private static String reject(String countedFrom) {
		return "{\"comment\":\"Came later\",\"countedFrom\":\"" + countedFrom + "\"}";
	}

	private ResultActions history() throws Exception {
		return mvc.perform(as(employee, get("/api/attendance/history?from=2026-12-21&to=2026-12-21")));
	}

	private ResultActions checkIn(int accuracy) throws Exception {
		return mvc.perform(as(employee, post("/api/attendance/check-in")).contentType(MediaType.APPLICATION_JSON)
			.content("{\"requestId\":\"" + UUID.randomUUID()
					+ "\",\"latitude\":51.09,\"longitude\":71.418,\"accuracyMeters\":" + accuracy + "}"));
	}

	private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	private String statusOf(long markId) {
		return jdbc.queryForObject("select status from attendance_record where id = ?", String.class, markId);
	}

	private long mark(long sessionId, String type) {
		return jdbc.queryForObject("select id from attendance_record where work_session_id = ? and type = ?",
				Long.class, sessionId, type);
	}

	/** Shift 09:00-18:00 of the start day, break 60 minutes, grace period 10 minutes. */
	private long session(String organization, String start, String end, String checkIn, String checkOut) {
		String day = start.substring(0, 10);
		Long id = jdbc.queryForObject("""
				insert into work_session (user_id, workplace_id, started_at, ended_at,
				shift_start, shift_end, break_minutes, grace_period_minutes)
				select u.id, w.id, ?::timestamptz, ?::timestamptz, ?::timestamptz, ?::timestamptz, 60, 10
				from app_user u join workplace w on w.organization_id = u.organization_id
				where u.email = ? returning id""", Long.class, local(start), local(end), local(day + " 09:00"),
				local(day + " 18:00"), "employee@" + organization + ".example");
		insertMark(id, "CHECK_IN", checkIn, start);
		if (end != null) {
			insertMark(id, "CHECK_OUT", checkOut, end);
		}
		return id;
	}

	private void insertMark(long sessionId, String type, String status, String time) {
		jdbc.update("""
				insert into attendance_record (user_id, workplace_id, work_session_id, client_request_id, type, status,
				latitude, longitude, accuracy_meters, distance_meters, recorded_at)
				select user_id, workplace_id, id, gen_random_uuid(), ?, ?, 51.09, 71.418, 80, 120, ?::timestamptz
				from work_session where id = ?""", type, status, local(time), sessionId);
	}

	private static String local(String time) {
		return time == null ? null : time + "+05";
	}

	private void createOrganization(String name) {
		Long id = jdbc.queryForObject("insert into organization (name) values (?) returning id", Long.class, name);
		jdbc.update("""
				insert into workplace (organization_id, name, address, latitude, longitude, radius_meters)
				values (?, ?, 'Address', 51.09, 71.418, 100)""", id, "Office " + name);
		for (String role : List.of("EMPLOYEE", "ADMINISTRATOR")) {
			String user = role.equals("EMPLOYEE") ? "employee" : "admin";
			jdbc.update("""
					insert into app_user (organization_id, email, password_hash, full_name, role)
					values (?, ?, ?, ?, ?)""", id, user + "@" + name + ".example", passwordEncoder.encode(PASSWORD),
					(role.equals("EMPLOYEE") ? "Employee " : "Admin ") + name, role);
		}
		jdbc.update("""
				insert into employee_workplace select u.id, w.id from app_user u
				join workplace w on w.organization_id = u.organization_id
				where u.organization_id = ? and u.role = 'EMPLOYEE'""", id);
	}

	private String login(String email) throws Exception {
		return JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.accessToken");
	}

}
