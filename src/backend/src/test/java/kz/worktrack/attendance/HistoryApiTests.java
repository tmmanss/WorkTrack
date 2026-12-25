package kz.worktrack.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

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
import org.testcontainers.junit.jupiter.Testcontainers;

/** Attendance history over HTTP (FR-22, FR-23, FR-26). Times in the test data are local, UTC+5. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class HistoryApiTests {

	private static final String PASSWORD = UUID.randomUUID().toString();

	private static final String EMPLOYEE = "employee@test.example";

	private static final String WEEK = "?from=2026-12-21&to=2026-12-27";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private String token;

	@BeforeEach
	void createEmployee() throws Exception {
		for (String table : List.of("mark_review", "attendance_record", "work_session", "employee_workplace",
				"refresh_token", "app_user", "work_schedule", "workplace", "organization")) {
			jdbc.update("delete from " + table);
		}
		jdbc.update("insert into organization (name) values ('Test')");
		jdbc.update("""
				insert into workplace (organization_id, name, address, latitude, longitude, radius_meters)
				select id, 'Office', 'Address', 51.09, 71.418, 100 from organization""");
		insertUser(EMPLOYEE);
		token = login(EMPLOYEE);
	}

	@Test
	void historyShowsDaysWithWorkedTimeAndStatuses() throws Exception {
		session("2026-12-21 09:00", "2026-12-21 18:00", true, "ACCEPTED", "ACCEPTED");
		session("2026-12-22 09:21", "2026-12-22 13:00", true, "NEEDS_REVIEW", "ACCEPTED");
		session("2026-12-22 14:00", "2026-12-22 17:30", true, "ACCEPTED", "ACCEPTED");
		rejected("2026-12-22 09:15");

		history(WEEK).andExpect(status().isOk())
			.andExpect(jsonPath("$.timeZone").value("Asia/Almaty"))
			.andExpect(jsonPath("$.days[*].date", contains("2026-12-22", "2026-12-21")))
			.andExpect(jsonPath("$.days[1].workedMinutes").value(480))
			.andExpect(jsonPath("$.days[1].breakMinutes").value(60))
			.andExpect(jsonPath("$.days[1].lateMinutes").value(0))
			.andExpect(jsonPath("$.days[1].needsReview").value(false))
			.andExpect(jsonPath("$.days[1].shiftStart").value("2026-12-21T04:00:00Z"))
			.andExpect(jsonPath("$.days[0].workedMinutes").value(429))
			.andExpect(jsonPath("$.days[0].breakMinutes").value(0))
			.andExpect(jsonPath("$.days[0].lateMinutes").value(21))
			.andExpect(jsonPath("$.days[0].earlyLeaveMinutes").value(30))
			.andExpect(jsonPath("$.days[0].needsReview").value(true))
			.andExpect(jsonPath("$.days[0].sessions[*].durationMinutes", contains(219, 210)))
			.andExpect(jsonPath("$.days[0].sessions[0].checkInStatus").value("NEEDS_REVIEW"))
			.andExpect(jsonPath("$.days[0].sessions[0].checkOutStatus").value("ACCEPTED"))
			.andExpect(jsonPath("$.days[0].sessions[0].workplaceName").value("Office"))
			.andExpect(jsonPath("$.days[0].rejectedAttempts", hasSize(1)))
			.andExpect(jsonPath("$.days[0].rejectedAttempts[0].type").value("CHECK_IN"));
	}

	@Test
	void openSessionIsShownButNotCounted() throws Exception {
		session("2026-12-21 09:00", null, true, "ACCEPTED", null);

		history(WEEK).andExpect(jsonPath("$.days[0].workedMinutes").value(0))
			.andExpect(jsonPath("$.days[0].sessions[0].endedAt", nullValue()))
			.andExpect(jsonPath("$.days[0].sessions[0].durationMinutes", nullValue()))
			.andExpect(jsonPath("$.days[0].sessions[0].checkOutStatus", nullValue()));
	}

	@Test
	void dayFollowsTheOrganizationTimeZoneAndTheStartOfTheSession() throws Exception {
		session("2026-12-22 00:30", "2026-12-22 02:00", false, "ACCEPTED", "ACCEPTED");
		session("2026-12-23 23:00", "2026-12-24 01:00", false, "ACCEPTED", "ACCEPTED");

		history("?from=2026-12-22&to=2026-12-23")
			.andExpect(jsonPath("$.days[*].date", contains("2026-12-23", "2026-12-22")))
			.andExpect(jsonPath("$.days[*].workedMinutes", contains(120, 90)))
			.andExpect(jsonPath("$.days[0].shiftStart", nullValue()));
		history("?from=2026-12-24&to=2026-12-24").andExpect(jsonPath("$.days", empty()));
	}

	@Test
	void employeeSeesOnlyOwnHistory() throws Exception {
		session("2026-12-21 09:00", "2026-12-21 18:00", true, "ACCEPTED", "ACCEPTED");
		rejected("2026-12-21 08:50");
		insertUser("other@test.example");
		token = login("other@test.example");

		history(WEEK).andExpect(status().isOk()).andExpect(jsonPath("$.days", empty()));
	}

	@Test
	void defaultPeriodIsThirtyDays() throws Exception {
		history("?to=2026-12-30").andExpect(jsonPath("$.from").value("2026-12-01"));
		history("").andExpect(status().isOk());
	}

	@ParameterizedTest
	@CsvSource({ "?from=2026-12-22&to=2026-12-21, from", "?from=2026-09-30&to=2026-12-31, from",
			"?from=1000-01-01, from", "?to=9999-12-31, to" })
	void invalidPeriodReturns400WithField(String query, String field) throws Exception {
		history(query).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors." + field).isNotEmpty());
	}

	@Test
	void periodLimitsAndFormat() throws Exception {
		history("?from=2026-10-01&to=2026-12-31").andExpect(status().isOk());
		history("?from=21.12.2026").andExpect(status().isBadRequest());
		mvc.perform(get("/api/attendance/history")).andExpect(status().isUnauthorized());
	}

	// Shift plan saved at check-in

	@Test
	void laterScheduleChangeDoesNotRewriteTheSession() throws Exception {
		assignSchedule("{1,2,3,4,5,6,7}");
		checkIn();
		jdbc.update("update work_schedule set start_time = '00:00', end_time = '01:00', break_minutes = 0");
		jdbc.update("update organization set grace_period_minutes = 0");

		assertThat(jdbc.queryForObject("""
				select shift_start = (date_trunc('day', started_at at time zone 'Asia/Almaty') + time '09:00')
				    at time zone 'Asia/Almaty'
				and shift_end = shift_start + interval '9 hours'
				and break_minutes = 60 and grace_period_minutes = 10 from work_session""", Boolean.class)).isTrue();
	}

	@Test
	void sessionOnNonWorkingDayHasNoPlan() throws Exception {
		int today = jdbc.queryForObject("select extract(isodow from now() at time zone 'Asia/Almaty')::int",
				Integer.class);
		assignSchedule("{" + (today % 7 + 1) + "}");

		checkIn();

		assertThat(jdbc.queryForObject("select count(*) from work_session where shift_start is null", Integer.class))
			.isEqualTo(1);
	}

	private void assignSchedule(String days) {
		jdbc.update("""
				insert into work_schedule (organization_id, name, working_days, start_time, end_time, break_minutes)
				select id, 'Schedule', ?::smallint[], '09:00', '18:00', 60 from organization""", days);
		jdbc.update("update app_user set work_schedule_id = (select id from work_schedule)");
		jdbc.update("insert into employee_workplace select u.id, w.id from app_user u, workplace w");
	}

	private void checkIn() throws Exception {
		mvc.perform(post("/api/attendance/check-in").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"requestId\":\"" + UUID.randomUUID()
					+ "\",\"latitude\":51.09,\"longitude\":71.418,\"accuracyMeters\":10}"))
			.andExpect(status().isOk());
	}

	private ResultActions history(String query) throws Exception {
		return mvc.perform(
				get("/api/attendance/history" + query).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	/** With a plan: shift 09:00-18:00 of the start day, break 60 minutes, grace period 10 minutes. */
	private void session(String start, String end, boolean withPlan, String checkIn, String checkOut) {
		Long id = jdbc.queryForObject("""
				insert into work_session (user_id, workplace_id, started_at, ended_at,
				shift_start, shift_end, break_minutes, grace_period_minutes)
				select u.id, w.id, ?::timestamptz, ?::timestamptz,
				case when ? then ?::timestamptz end, case when ? then ?::timestamptz end,
				case when ? then 60 end, case when ? then 10 end
				from app_user u, workplace w returning id""", Long.class, local(start), local(end), withPlan,
				local(start.substring(0, 10) + " 09:00"), withPlan, local(start.substring(0, 10) + " 18:00"), withPlan,
				withPlan);
		mark("CHECK_IN", checkIn, start, id);
		if (end != null) {
			mark("CHECK_OUT", checkOut, end, id);
		}
	}

	private void rejected(String time) {
		mark("CHECK_IN", "REJECTED", time, null);
	}

	private void mark(String type, String status, String time, Long sessionId) {
		jdbc.update("""
				insert into attendance_record (user_id, workplace_id, work_session_id, client_request_id, type, status,
				latitude, longitude, accuracy_meters, distance_meters, recorded_at)
				select u.id, w.id, ?, gen_random_uuid(), ?, ?, 51.09, 71.418, 10, 5, ?::timestamptz
				from app_user u, workplace w""", sessionId, type, status, local(time));
	}

	private static String local(String time) {
		return time == null ? null : time + "+05";
	}

	private void insertUser(String email) {
		jdbc.update("""
				insert into app_user (organization_id, email, password_hash, full_name, role)
				select id, ?, ?, 'Test User', 'EMPLOYEE' from organization""", email, passwordEncoder.encode(PASSWORD));
	}

	private String login(String email) throws Exception {
		return JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.accessToken");
	}

}
