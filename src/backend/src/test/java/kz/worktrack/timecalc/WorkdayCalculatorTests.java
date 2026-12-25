package kz.worktrack.timecalc;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Expected values are calculated by hand (FR-22, FR-23). Shift 09:00-18:00, break 60 min, grace period 10 min. */
class WorkdayCalculatorTests {

	private static final ShiftPlan PLAN = new ShiftPlan(at("09:00"), at("18:00"), 60, 10);

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', textBlock = """
			# name                              | sessions                              | worked | break | late | early
			full day                            | 09:00-18:00                           | 480    | 60    | 0    | 0
			late and early leaving              | 09:21-17:30                           | 429    | 60    | 21   | 30
			short day keeps its time            | 09:00-11:00                           | 120    | 0     | 0    | 420
			exactly half of the shift           | 09:00-13:30                           | 270    | 0     | 0    | 270
			part of the break                   | 09:00-14:00                           | 270    | 30    | 0    | 240
			lunch marked by the employee        | 09:00-13:00 14:00-18:00               | 480    | 0     | 0    | 0
			short lunch marked, rest deducted   | 09:00-13:00 13:20-18:00               | 480    | 40    | 0    | 0
			long pause is not worked time       | 09:00-12:00 15:00-18:00               | 360    | 0     | 0    | 0
			came early and stayed longer        | 08:00-19:00                           | 600    | 60    | 0    | 0
			three sessions                      | 09:05-11:00 11:10-15:00 15:10-18:00   | 475    | 40    | 0    | 0
			left before the shift started       | 05:00-06:00                           | 60     | 0     | 0    | 540
			came after the shift ended          | 20:00-21:00                           | 60     | 0     | 540  | 0
			only an open session                | 09:30-                                | 0      | 0     | 30   | 0
			closed and open session             | 09:00-13:00 14:00-                    | 240    | 0     | 0    | 0
			""")
	void dayIsCalculatedAsByHand(String name, String sessions, long worked, long breakMinutes, long late,
			long early) {
		assertThat(WorkdayCalculator.calculate(intervals(sessions), PLAN))
			.isEqualTo(new WorkdayResult(worked, breakMinutes, late, early));
	}

	@ParameterizedTest
	@CsvSource({ "09:10:00, 0", "09:10:59, 0", "09:11:00, 11", "08:59:59, 0" })
	void latenessStartsAfterTheGracePeriod(String arrival, long expected) {
		assertThat(WorkdayCalculator.calculate(intervals(arrival + "-18:00"), PLAN).lateMinutes())
			.isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({ "17:50:00, 0", "17:49:59, 11", "17:49:00, 11", "18:30:00, 0" })
	void earlyLeavingStartsBeforeTheGracePeriod(String leaving, long expected) {
		assertThat(WorkdayCalculator.calculate(intervals("09:00-" + leaving), PLAN).earlyLeaveMinutes())
			.isEqualTo(expected);
	}

	@Test
	void withoutPlanOnlyPresenceIsCounted() {
		assertThat(WorkdayCalculator.calculate(intervals("11:00-20:00"), null))
			.isEqualTo(new WorkdayResult(540, 0, 0, 0));
	}

	@Test
	void zeroBreakIsNeverDeducted() {
		ShiftPlan plan = new ShiftPlan(at("09:00"), at("18:00"), 0, 10);

		assertThat(WorkdayCalculator.calculate(intervals("09:00-18:00"), plan).workedMinutes()).isEqualTo(540);
	}

	private static List<WorkInterval> intervals(String sessions) {
		return Arrays.stream(sessions.split(" ")).map(session -> {
			String[] times = session.split("-", -1);
			return new WorkInterval(at(times[0]), times[1].isEmpty() ? null : at(times[1]));
		}).toList();
	}

	private static Instant at(String time) {
		return Instant.parse("2026-12-21T" + (time.length() == 5 ? time + ":00" : time) + "Z");
	}

}
