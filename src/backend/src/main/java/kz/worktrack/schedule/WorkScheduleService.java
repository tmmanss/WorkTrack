package kz.worktrack.schedule;

import java.time.Clock;
import java.util.List;

import kz.worktrack.common.NotFoundException;
import kz.worktrack.organization.OrganizationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Schedules of one organization (FR-09). */
@Service
@Transactional
public class WorkScheduleService {

	private final WorkScheduleRepository schedules;

	private final OrganizationRepository organizations;

	private final Clock clock;

	WorkScheduleService(WorkScheduleRepository schedules, OrganizationRepository organizations, Clock clock) {
		this.schedules = schedules;
		this.organizations = organizations;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<WorkScheduleResponse> list(Long organizationId) {
		return schedules.findByOrganizationIdOrderByNameAscIdAsc(organizationId)
			.stream()
			.map(WorkScheduleResponse::of)
			.toList();
	}

	@Transactional(readOnly = true)
	public WorkScheduleResponse get(Long organizationId, Long id) {
		return WorkScheduleResponse.of(find(organizationId, id));
	}

	WorkScheduleResponse create(Long organizationId, WorkScheduleRequest request) {
		WorkSchedule schedule = new WorkSchedule(organizations.getReferenceById(organizationId), clock.instant());
		apply(schedule, request);
		return WorkScheduleResponse.of(schedules.save(schedule));
	}

	WorkScheduleResponse update(Long organizationId, Long id, WorkScheduleRequest request) {
		WorkSchedule schedule = find(organizationId, id);
		apply(schedule, request);
		return WorkScheduleResponse.of(schedule);
	}

	private static void apply(WorkSchedule schedule, WorkScheduleRequest request) {
		schedule.update(request.name().strip(), request.workingDays(), request.startTime(), request.endTime(),
				request.breakMinutes());
	}

	private WorkSchedule find(Long organizationId, Long id) {
		return schedules.findByIdAndOrganizationId(id, organizationId)
			.orElseThrow(() -> new NotFoundException("Schedule not found"));
	}

}
