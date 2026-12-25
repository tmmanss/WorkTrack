package kz.worktrack.attendance;

/**
 * Distance on the WGS84 ellipsoid (ADR-15): both points are converted to Earth-centred coordinates,
 * the straight line between them is measured and corrected for the curvature of the Earth.
 */
final class GeoDistance {

	private static final double EQUATORIAL_RADIUS_METERS = 6_378_137.0;

	private static final double FLATTENING = 1 / 298.257223563;

	private static final double ECCENTRICITY_SQUARED = FLATTENING * (2 - FLATTENING);

	private static final double MEAN_RADIUS_METERS = 6_371_008.8;

	private GeoDistance() {
	}

	static double meters(double latitude1, double longitude1, double latitude2, double longitude2) {
		double[] a = toEarthCentred(latitude1, longitude1);
		double[] b = toEarthCentred(latitude2, longitude2);
		double chord = Math.hypot(Math.hypot(a[0] - b[0], a[1] - b[1]), a[2] - b[2]);
		return 2 * MEAN_RADIUS_METERS * Math.asin(Math.min(1, chord / (2 * MEAN_RADIUS_METERS)));
	}

	private static double[] toEarthCentred(double latitude, double longitude) {
		double lat = Math.toRadians(latitude);
		double lon = Math.toRadians(longitude);
		double normal = EQUATORIAL_RADIUS_METERS / Math.sqrt(1 - ECCENTRICITY_SQUARED * Math.pow(Math.sin(lat), 2));
		return new double[] { normal * Math.cos(lat) * Math.cos(lon), normal * Math.cos(lat) * Math.sin(lon),
				normal * (1 - ECCENTRICITY_SQUARED) * Math.sin(lat) };
	}

}
