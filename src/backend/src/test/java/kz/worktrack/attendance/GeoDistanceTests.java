package kz.worktrack.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/** Reference distances come from tests/experiments/geodesic_reference.py (geographiclib, WGS84). */
class GeoDistanceTests {

	/** NFR-09 allows 1 m; the formula is expected to be much closer. */
	@ParameterizedTest
	@CsvFileSource(resources = "/geodesic-reference.csv", numLinesToSkip = 1)
	void errorIsFarBelowOneMeter(double lat1, double lon1, double lat2, double lon2, double expected) {
		assertThat(GeoDistance.meters(lat1, lon1, lat2, lon2)).isCloseTo(expected, within(0.01));
	}

	@Test
	void samePointIsZero() {
		assertThat(GeoDistance.meters(51.09, 71.418, 51.09, 71.418)).isZero();
	}

	@Test
	void pointsOnBothSidesOfTheDateLineAreClose() {
		assertThat(GeoDistance.meters(0, 179.9999, 0, -179.9999)).isCloseTo(22.264, within(0.01));
	}

	@Test
	void oppositePointsAreFarApart() {
		assertThat(GeoDistance.meters(0, 0, 0, 180)).isGreaterThan(19_000_000);
	}

}
