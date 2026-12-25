package kz.worktrack.workplace;

public record WorkplaceResponse(Long id, String name, String address, double latitude, double longitude,
		double radiusMeters, boolean active) {

	public static WorkplaceResponse of(Workplace workplace) {
		return new WorkplaceResponse(workplace.getId(), workplace.getName(), workplace.getAddress(),
				workplace.getLatitude(), workplace.getLongitude(), workplace.getRadiusMeters(), workplace.isActive());
	}

}
