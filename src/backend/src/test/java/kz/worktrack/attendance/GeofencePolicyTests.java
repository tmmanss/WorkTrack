package kz.worktrack.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Radius 100 m, accuracy threshold 50 m (FR-14, FR-15). */
class GeofencePolicyTests {

	@ParameterizedTest(name = "{0}")
	@CsvSource({
			"'in the centre', 0, 5, ACCEPTED",
			"'inside', 80, 20, ACCEPTED",
			"'exactly on the edge', 100, 10, ACCEPTED",
			"'inside, accuracy at the threshold', 80, 50, ACCEPTED",
			"'just outside, zone within accuracy', 105, 10, NEEDS_REVIEW",
			"'outside, accuracy touches the edge', 110, 10, NEEDS_REVIEW",
			"'outside', 110.1, 10, REJECTED",
			"'far away', 5000, 50, REJECTED",
			"'inside, poor accuracy', 10, 50.1, NEEDS_REVIEW",
			"'far away, poor accuracy', 5000, 85, NEEDS_REVIEW",
			"'inside, unknown accuracy', 10, 0, NEEDS_REVIEW" })
	void decision(String name, double distance, double accuracy, MarkStatus expected) {
		assertThat(GeofencePolicy.decide(distance, 100, accuracy, 50)).isEqualTo(expected);
	}

}
