package kz.worktrack.auth;

import java.util.Comparator;
import java.util.List;

import kz.worktrack.schedule.WorkSchedule;

public record EmployeeResponse(Long id, String email, String fullName, boolean active, NamedItem schedule,
		List<NamedItem> workplaces) {

	public record NamedItem(Long id, String name) {
	}

	static EmployeeResponse of(AppUser user) {
		WorkSchedule schedule = user.getWorkSchedule();
		return new EmployeeResponse(user.getId(), user.getEmail(), user.getFullName(), user.isActive(),
				schedule == null ? null : new NamedItem(schedule.getId(), schedule.getName()),
				user.getWorkplaces()
					.stream()
					.map(workplace -> new NamedItem(workplace.getId(), workplace.getName()))
					.sorted(Comparator.comparing(NamedItem::name).thenComparing(NamedItem::id))
					.toList());
	}

}
