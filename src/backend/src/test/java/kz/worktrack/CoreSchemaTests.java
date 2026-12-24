package kz.worktrack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import kz.worktrack.auth.AppUser;
import kz.worktrack.auth.Role;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Schema V1 with demo data on an empty PostgreSQL: seed content and database constraints.
 * Context start also proves that Hibernate {@code ddl-auto=validate} accepts the entities.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@Transactional
class CoreSchemaTests {

	private static final String DEMO_PASSWORD = UUID.randomUUID().toString();

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManager entityManager;

	@DynamicPropertySource
	static void demoData(DynamicPropertyRegistry registry) {
		registry.add("spring.flyway.locations", () -> "classpath:db/migration,classpath:db/demo");
		registry.add("spring.flyway.placeholders.demo_password", () -> DEMO_PASSWORD);
	}

	@Test
	void demoUsersHaveBcryptHashOfConfiguredPassword() {
		List<String> hashes = jdbc.queryForList("select password_hash from app_user", String.class);

		assertThat(hashes).hasSize(2)
			.allMatch(hash -> new BCryptPasswordEncoder().matches(DEMO_PASSWORD, hash));
	}

	@Test
	void demoEmployeeIsMappedWithScheduleAndWorkplace() {
		AppUser employee = entityManager
			.createQuery("from AppUser where email = 'employee@demo.example'", AppUser.class)
			.getSingleResult();

		assertThat(employee.getRole()).isEqualTo(Role.EMPLOYEE);
		assertThat(employee.isActive()).isTrue();
		assertThat(employee.getWorkSchedule().getWorkingDays()).containsExactly((short) 1, (short) 2, (short) 3, (short) 4, (short) 5);
		assertThat(employee.getWorkplaces()).hasSize(1);
	}

	@Test
	void allMomentsAreStoredWithTimeZone() {
		assertThat(jdbc.queryForList("""
				select table_name || '.' || column_name from information_schema.columns
				where table_schema = current_schema() and data_type = 'timestamp without time zone'
				and table_name <> 'flyway_schema_history'""", String.class)).isEmpty();
	}

	@Test
	void emailIsUniqueIgnoringCase() {
		assertViolates("app_user_email_key", """
				insert into app_user (organization_id, email, password_hash, full_name, role)
				select organization_id, upper(email), password_hash, full_name, role from app_user
				where email = 'employee@demo.example'""");
	}

	@Test
	void secondOpenSessionIsRefused() {
		openSession();

		assertViolates("work_session_one_open_per_user", INSERT_SESSION);
	}

	@Test
	void newSessionIsAllowedAfterThePreviousOneIsClosed() {
		openSession();
		jdbc.update("update work_session set ended_at = started_at + interval '8 hours'");
		openSession();

		assertThat(jdbc.queryForObject("select count(*) from work_session", Integer.class)).isEqualTo(2);
	}

	@Test
	void repeatedClientRequestIsRefused() {
		UUID requestId = UUID.randomUUID();
		insertMark(requestId, "REJECTED");

		assertThatThrownBy(() -> insertMark(requestId, "REJECTED"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("attendance_record_request_key");
	}

	@Test
	void acceptedMarkNeedsSession() {
		assertThatThrownBy(() -> insertMark(UUID.randomUUID(), "ACCEPTED"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("attendance_record_accepted_has_session");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			workplace_latitude_check          | update workplace set latitude = 90.1
			workplace_longitude_check         | update workplace set longitude = -180.1
			workplace_radius_meters_check     | update workplace set radius_meters = 0
			workplace_radius_meters_check     | update workplace set radius_meters = 'NaN'
			work_schedule_end_after_start     | update work_schedule set end_time = start_time, break_minutes = 0
			work_schedule_break_fits_shift    | update work_schedule set break_minutes = 540
			work_schedule_days_valid          | update work_schedule set working_days = '{0,8}'
			work_schedule_days_valid          | update work_schedule set working_days = '{}'
			app_user_role_check               | update app_user set role = 'OWNER'
			""")
	void invalidValuesAreRefused(String constraint, String sql) {
		assertViolates(constraint, sql);
	}

	private static final String INSERT_SESSION = """
			insert into work_session (user_id, workplace_id, started_at)
			select user_id, workplace_id, now() from employee_workplace""";

	private void openSession() {
		jdbc.update(INSERT_SESSION);
	}

	private void insertMark(UUID requestId, String status) {
		jdbc.update("""
				insert into attendance_record (user_id, workplace_id, client_request_id, type, status,
				latitude, longitude, accuracy_meters, distance_meters, recorded_at)
				select user_id, workplace_id, ?, 'CHECK_IN', ?, 51.09, 71.418, 10, 5, now()
				from employee_workplace""", requestId, status);
	}

	private void assertViolates(String constraint, String sql) {
		assertThatThrownBy(() -> jdbc.update(sql)).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining(constraint);
	}

}
