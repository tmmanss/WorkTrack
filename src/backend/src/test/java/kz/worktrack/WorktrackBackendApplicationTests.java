package kz.worktrack;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Smoke test: the application context starts against a real PostgreSQL (Testcontainers, ADR-8).
 * Skipped when Docker is not available (local development); always runs in CI.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class WorktrackBackendApplicationTests {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void contextLoads() {
	}

	@Test
	void databaseIsReachable() {
		Integer result = jdbcTemplate.queryForObject("select 1", Integer.class);
		assertThat(result).isEqualTo(1);
	}

	@Test
	void demoDataIsNotAppliedByDefault() {
		assertThat(jdbcTemplate.queryForObject("select count(*) from app_user", Integer.class)).isZero();
	}

}
