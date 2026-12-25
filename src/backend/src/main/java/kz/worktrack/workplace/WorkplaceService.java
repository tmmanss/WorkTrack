package kz.worktrack.workplace;

import java.time.Clock;
import java.util.List;

import kz.worktrack.common.NotFoundException;
import kz.worktrack.organization.OrganizationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Workplaces of one organization (FR-06, FR-07). */
@Service
@Transactional
public class WorkplaceService {

	private final WorkplaceRepository workplaces;

	private final OrganizationRepository organizations;

	private final Clock clock;

	WorkplaceService(WorkplaceRepository workplaces, OrganizationRepository organizations, Clock clock) {
		this.workplaces = workplaces;
		this.organizations = organizations;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<WorkplaceResponse> list(Long organizationId) {
		return workplaces.findByOrganizationIdOrderByNameAscIdAsc(organizationId)
			.stream()
			.map(WorkplaceResponse::of)
			.toList();
	}

	@Transactional(readOnly = true)
	public WorkplaceResponse get(Long organizationId, Long id) {
		return WorkplaceResponse.of(find(organizationId, id));
	}

	WorkplaceResponse create(Long organizationId, WorkplaceRequest request) {
		Workplace workplace = new Workplace(organizations.getReferenceById(organizationId), clock.instant());
		apply(workplace, request);
		return WorkplaceResponse.of(workplaces.save(workplace));
	}

	WorkplaceResponse update(Long organizationId, Long id, WorkplaceRequest request) {
		Workplace workplace = find(organizationId, id);
		apply(workplace, request);
		return WorkplaceResponse.of(workplace);
	}

	public WorkplaceResponse setActive(Long organizationId, Long id, boolean active) {
		Workplace workplace = find(organizationId, id);
		workplace.setActive(active);
		return WorkplaceResponse.of(workplace);
	}

	private static void apply(Workplace workplace, WorkplaceRequest request) {
		workplace.update(request.name().strip(), request.address().strip(), request.latitude(), request.longitude(),
				request.radiusMeters());
	}

	private Workplace find(Long organizationId, Long id) {
		return workplaces.findByIdAndOrganizationId(id, organizationId)
			.orElseThrow(() -> new NotFoundException("Workplace not found"));
	}

}
