package kz.worktrack.attendance;

/** Decision about a mark from distance and GPS accuracy (FR-14, FR-15; policy P1 in docs/09). */
final class GeofencePolicy {

	private GeofencePolicy() {
	}

	/** Accuracy 0 is not possible for a real measurement and is treated as unknown. */
	static MarkStatus decide(double distanceMeters, double radiusMeters, double accuracyMeters,
			double accuracyThresholdMeters) {
		if (accuracyMeters <= 0 || accuracyMeters > accuracyThresholdMeters) {
			return MarkStatus.NEEDS_REVIEW;
		}
		if (distanceMeters <= radiusMeters) {
			return MarkStatus.ACCEPTED;
		}
		return distanceMeters - accuracyMeters <= radiusMeters ? MarkStatus.NEEDS_REVIEW : MarkStatus.REJECTED;
	}

}
