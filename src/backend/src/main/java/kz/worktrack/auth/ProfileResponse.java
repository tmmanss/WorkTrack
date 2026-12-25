package kz.worktrack.auth;

import java.util.Comparator;
import java.util.List;

import kz.worktrack.organization.Organization;
import kz.worktrack.workplace.WorkplaceResponse;

public record ProfileResponse(Long id, String email, String fullName, Role role, OrganizationInfo organization,
		List<WorkplaceResponse> workplaces) {

	public record OrganizationInfo(Long id, String name, String timeZone) {
	}

	static ProfileResponse of(AppUser user) {
		Organization organization = user.getOrganization();
		return new ProfileResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
				new OrganizationInfo(organization.getId(), organization.getName(), organization.getTimeZone()),
				user.getWorkplaces()
					.stream()
					.map(WorkplaceResponse::of)
					.sorted(Comparator.comparing(WorkplaceResponse::name).thenComparing(WorkplaceResponse::id))
					.toList());
	}

}
