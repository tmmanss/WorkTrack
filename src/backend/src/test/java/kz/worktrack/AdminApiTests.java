package kz.worktrack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Workplaces, schedules, employees and own profile over HTTP (IT-03 to IT-10). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "OPENAPI_ENABLED=true")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AdminApiTests {

	private static final String PASSWORD = UUID.randomUUID().toString();

	private static final String WORKPLACE = """
			{"name":"Office","address":"Astana","latitude":51.09,"longitude":71.418,"radiusMeters":100}""";

	private static final String SCHEDULE = """
			{"name":"Weekdays","workingDays":[5,1,2,3,4],"startTime":"09:00","endTime":"18:00","breakMinutes":60}""";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping mappings;

	private String admin;

	private String otherAdmin;

	@BeforeEach
	void createTwoOrganizations() throws Exception {
		for (String table : new String[] { "employee_workplace", "refresh_token", "app_user", "workplace",
				"work_schedule", "organization" }) {
			jdbc.update("delete from " + table);
		}
		String hash = passwordEncoder.encode(PASSWORD);
		for (String name : new String[] { "one", "two" }) {
			jdbc.update("insert into organization (name) values (?)", name);
			jdbc.update("""
					insert into app_user (organization_id, email, password_hash, full_name, role)
					select id, ?, ?, 'Admin', 'ADMINISTRATOR' from organization where name = ?""",
					"admin@" + name + ".example", hash, name);
		}
		admin = login("admin@one.example", PASSWORD);
		otherAdmin = login("admin@two.example", PASSWORD);
	}

	// Access

	@Test
	void everyAdminEndpointIsForbiddenForEmployeeAndClosedWithoutToken() throws Exception {
		createEmployee("e@one.example");
		String employee = login("e@one.example", PASSWORD);
		int checked = 0;
		for (var mapping : mappings.getHandlerMethods().keySet()) {
			for (String pattern : mapping.getPatternValues()) {
				if (!pattern.startsWith("/api/admin")) {
					continue;
				}
				String path = pattern.replaceAll("\\{\\w+}", "1");
				for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
					HttpMethod httpMethod = method.asHttpMethod();
					mvc.perform(request(httpMethod, path)).andExpect(status().isUnauthorized());
					mvc.perform(as(employee, request(httpMethod, path))).andExpect(status().isForbidden());
					checked++;
				}
			}
		}
		assertThat(checked).isGreaterThanOrEqualTo(19);
	}

	@Test
	void objectsOfAnotherOrganizationAreNotFound() throws Exception {
		long workplace = create("/api/admin/workplaces", WORKPLACE);
		long schedule = create("/api/admin/schedules", SCHEDULE);
		long employee = createEmployee("e@one.example");
		long foreignEmployee = id(send(otherAdmin, post("/api/admin/employees"), employeeJson("e@two.example")));

		for (String path : new String[] { "workplaces/" + workplace, "schedules/" + schedule,
				"employees/" + employee }) {
			mvc.perform(as(otherAdmin, get("/api/admin/" + path))).andExpect(status().isNotFound());
		}
		send(otherAdmin, put("/api/admin/workplaces/" + workplace), WORKPLACE).andExpect(status().isNotFound());
		send(otherAdmin, put("/api/admin/schedules/" + schedule), SCHEDULE).andExpect(status().isNotFound());
		mvc.perform(as(otherAdmin, post("/api/admin/workplaces/" + workplace + "/deactivate")))
			.andExpect(status().isNotFound());
		mvc.perform(as(otherAdmin, post("/api/admin/employees/" + employee + "/deactivate")))
			.andExpect(status().isNotFound());
		send(otherAdmin, put("/api/admin/employees/" + employee + "/password"), "{\"password\":\"new-password\"}")
			.andExpect(status().isNotFound());
		assignWorkplaces(otherAdmin, foreignEmployee, workplace).andExpect(status().isNotFound());
		assignSchedule(otherAdmin, foreignEmployee, schedule).andExpect(status().isNotFound());
		mvc.perform(as(otherAdmin, get("/api/admin/workplaces"))).andExpect(jsonPath("$", empty()));
		mvc.perform(as(otherAdmin, get("/api/admin/schedules"))).andExpect(jsonPath("$", empty()));
		mvc.perform(as(otherAdmin, get("/api/admin/employees"))).andExpect(jsonPath("$", hasSize(1)));
	}

	// Workplaces

	@Test
	void workplaceIsCreatedUpdatedDeactivatedAndActivated() throws Exception {
		long id = create("/api/admin/workplaces", WORKPLACE);
		String path = "/api/admin/workplaces/" + id;

		send(admin, put(path), WORKPLACE.replace("Office", "Warehouse").replace("100}", "250.5}"))
			.andExpect(status().isOk());
		mvc.perform(as(admin, get(path)))
			.andExpect(jsonPath("$.name").value("Warehouse"))
			.andExpect(jsonPath("$.latitude").value(51.09))
			.andExpect(jsonPath("$.radiusMeters").value(250.5))
			.andExpect(jsonPath("$.active").value(true));
		mvc.perform(as(admin, post(path + "/deactivate"))).andExpect(jsonPath("$.active").value(false));
		mvc.perform(as(admin, get(path))).andExpect(jsonPath("$.active").value(false));
		mvc.perform(as(admin, post(path + "/activate"))).andExpect(jsonPath("$.active").value(true));
	}

	@ParameterizedTest
	@CsvSource({ "latitude, 90.1", "latitude, -90.1", "longitude, 180.1", "longitude, -180.1", "radiusMeters, 0",
			"radiusMeters, -5", "radiusMeters, 1e999", "latitude, null", "latitude, '\"NaN\"'", "latitude, '\"abc\"'",
			"name, '\" \"'", "address, null" })
	void invalidWorkplaceReturns400WithField(String field, String value) throws Exception {
		send(admin, post("/api/admin/workplaces"), withValue(WORKPLACE, field, value))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors." + field).isNotEmpty());
	}

	// Schedules

	@Test
	void scheduleIsCreatedAndUpdated() throws Exception {
		long id = create("/api/admin/schedules", SCHEDULE);

		send(admin, put("/api/admin/schedules/" + id), SCHEDULE.replace("18:00", "17:30")).andExpect(status().isOk());

		mvc.perform(as(admin, get("/api/admin/schedules/" + id)))
			.andExpect(jsonPath("$.workingDays", contains(1, 2, 3, 4, 5)))
			.andExpect(jsonPath("$.startTime").value("09:00"))
			.andExpect(jsonPath("$.endTime").value("17:30"))
			.andExpect(jsonPath("$.breakMinutes").value(60));
	}

	@ParameterizedTest
	@CsvSource({ "endTime, '\"09:00\"'", "endTime, '\"06:00\"'", "endTime, '\"25:00\"'", "startTime, null",
			"breakMinutes, 540", "breakMinutes, -1", "workingDays, []" })
	void invalidScheduleReturns400WithField(String field, String value) throws Exception {
		send(admin, post("/api/admin/schedules"), withValue(SCHEDULE, field, value))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors." + field).isNotEmpty());
	}

	@ParameterizedTest
	@ValueSource(strings = { "[0]", "[8]", "[null]" })
	void unknownWorkingDayReturns400(String days) throws Exception {
		send(admin, post("/api/admin/schedules"), withValue(SCHEDULE, "workingDays", days))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors").isNotEmpty());
	}

	// Employees

	@Test
	void createdEmployeeCanLogInAndDeactivatedCannot() throws Exception {
		long id = createEmployee("e@one.example");
		String refreshToken = JsonPath.read(body(postLogin("e@one.example", PASSWORD).andExpect(status().isOk())),
				"$.refreshToken");

		mvc.perform(as(admin, post("/api/admin/employees/" + id + "/deactivate")))
			.andExpect(jsonPath("$.active").value(false));

		postLogin("e@one.example", PASSWORD).andExpect(status().isUnauthorized());
		mvc.perform(as(admin, post("/api/admin/employees/" + id + "/activate"))).andExpect(status().isOk());
		refresh(refreshToken).andExpect(status().isUnauthorized());
		postLogin("e@one.example", PASSWORD).andExpect(status().isOk());
	}

	@Test
	void passwordResetClosesSessionsAndReplacesThePassword() throws Exception {
		long id = createEmployee("e@one.example");
		String refreshToken = JsonPath.read(body(postLogin("e@one.example", PASSWORD)), "$.refreshToken");

		send(admin, put("/api/admin/employees/" + id + "/password"), "{\"password\":\"new-password\"}")
			.andExpect(status().isNoContent());

		refresh(refreshToken).andExpect(status().isUnauthorized());
		postLogin("e@one.example", PASSWORD).andExpect(status().isUnauthorized());
		postLogin("e@one.example", "new-password").andExpect(status().isOk());
	}

	@Test
	void employeeIsUpdated() throws Exception {
		long id = createEmployee("e@one.example");

		send(admin, put("/api/admin/employees/" + id), """
				{"email":"E@one.example","fullName":"New Name"}""").andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value("E@one.example"))
			.andExpect(jsonPath("$.fullName").value("New Name"));
	}

	@Test
	void emailUsedInAnyOrganizationReturns409() throws Exception {
		long id = createEmployee("e@one.example");

		send(admin, post("/api/admin/employees"), employeeJson("ADMIN@two.example"))
			.andExpect(status().isConflict());
		send(admin, put("/api/admin/employees/" + id), """
				{"email":"admin@one.example","fullName":"Name"}""").andExpect(status().isConflict());
	}

	@Test
	void invalidEmployeeReturns400WithField() throws Exception {
		send(admin, post("/api/admin/employees"), """
				{"email":"not-an-email","fullName":"","password":"short"}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.email").exists())
			.andExpect(jsonPath("$.errors.fullName").exists())
			.andExpect(jsonPath("$.errors.password").exists());
		send(admin, post("/api/admin/employees"), """
				{"email":"e@one.example","fullName":"Name","password":"%s"}""".formatted("п".repeat(40)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.password").exists());
	}

	@Test
	void administratorsAreNotManagedAsEmployees() throws Exception {
		Long adminId = jdbc.queryForObject("select id from app_user where email = 'admin@one.example'", Long.class);

		mvc.perform(as(admin, post("/api/admin/employees/" + adminId + "/deactivate")))
			.andExpect(status().isNotFound());
		mvc.perform(as(admin, get("/api/admin/employees"))).andExpect(jsonPath("$", empty()));
	}

	@Test
	void workplacesAndScheduleAreAssignedReplacedAndRemoved() throws Exception {
		long employee = createEmployee("e@one.example");
		long first = create("/api/admin/workplaces", WORKPLACE);
		long second = create("/api/admin/workplaces", WORKPLACE.replace("Office", "Warehouse"));
		long schedule = create("/api/admin/schedules", SCHEDULE);

		assignWorkplaces(admin, employee, first).andExpect(status().isOk());
		assignWorkplaces(admin, employee, first, second).andExpect(status().isOk());
		assignSchedule(admin, employee, schedule).andExpect(status().isOk());
		mvc.perform(as(admin, get("/api/admin/employees")))
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].workplaces[*].name", contains("Office", "Warehouse")))
			.andExpect(jsonPath("$[0].schedule.name").value("Weekdays"));

		assignWorkplaces(admin, employee).andExpect(jsonPath("$.workplaces", empty()));
		assignSchedule(admin, employee, null).andExpect(jsonPath("$.schedule", nullValue()));
		mvc.perform(as(admin, get("/api/admin/employees/" + employee)))
			.andExpect(jsonPath("$.workplaces", empty()))
			.andExpect(jsonPath("$.schedule", nullValue()));
	}

	// Own data

	@Test
	void employeeSeesOnlyOwnProfileAndSchedule() throws Exception {
		long first = createEmployee("first@one.example");
		long second = createEmployee("second@one.example");
		assignSchedule(admin, first, create("/api/admin/schedules", SCHEDULE));
		assignSchedule(admin, second, create("/api/admin/schedules", SCHEDULE.replace("Weekdays", "Short")));
		assignWorkplaces(admin, first, create("/api/admin/workplaces", WORKPLACE));
		String token = login("first@one.example", PASSWORD);

		mvc.perform(as(token, get("/api/me/schedule").param("id", String.valueOf(second))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Weekdays"));
		mvc.perform(as(token, get("/api/me")))
			.andExpect(jsonPath("$.email").value("first@one.example"))
			.andExpect(jsonPath("$.role").value("EMPLOYEE"))
			.andExpect(jsonPath("$.organization.name").value("one"))
			.andExpect(jsonPath("$.workplaces[*].name", contains("Office")))
			.andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	void missingScheduleReturns404() throws Exception {
		createEmployee("e@one.example");

		mvc.perform(as(login("e@one.example", PASSWORD), get("/api/me/schedule"))).andExpect(status().isNotFound());
	}

	// Documentation

	@Test
	void swaggerUiAndApiDescriptionAreAvailableWhenEnabled() throws Exception {
		mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
		mvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/api/admin/workplaces'].post").exists())
			.andExpect(jsonPath("$.paths['/api/me'].get.parameters").doesNotExist())
			.andExpect(jsonPath("$.components.securitySchemes.accessToken.scheme").value("bearer"));
	}

	private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	private ResultActions send(String token, MockHttpServletRequestBuilder request, String json) throws Exception {
		return mvc.perform(as(token, request).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private long create(String path, String json) throws Exception {
		return id(send(admin, post(path), json));
	}

	private long createEmployee(String email) throws Exception {
		return create("/api/admin/employees", employeeJson(email));
	}

	private static String employeeJson(String email) {
		return "{\"email\":\"%s\",\"fullName\":\"Employee\",\"password\":\"%s\"}".formatted(email, PASSWORD);
	}

	private ResultActions assignWorkplaces(String token, long employee, Long... ids) throws Exception {
		return send(token, put("/api/admin/employees/" + employee + "/workplaces"),
				"{\"workplaceIds\":" + Arrays.toString(ids) + "}");
	}

	private ResultActions assignSchedule(String token, long employee, Long id) throws Exception {
		return send(token, put("/api/admin/employees/" + employee + "/schedule"), "{\"scheduleId\":" + id + "}");
	}

	private ResultActions postLogin(String email, String password) throws Exception {
		return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
	}

	private String login(String email, String password) throws Exception {
		return JsonPath.read(body(postLogin(email, password).andExpect(status().isOk())), "$.accessToken");
	}

	private ResultActions refresh(String token) throws Exception {
		return mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
			.content("{\"refreshToken\":\"%s\"}".formatted(token)));
	}

	private static String withValue(String json, String field, String value) {
		return json.replaceFirst("\"" + field + "\":(\\[[^]]*]|\"[^\"]*\"|[^,}]+)", "\"" + field + "\":" + value);
	}

	private static long id(ResultActions result) throws Exception {
		return JsonPath.<Number>read(body(result.andExpect(status().isCreated())), "$.id").longValue();
	}

	private static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

}
