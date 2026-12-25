package kz.worktrack.schedule;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, Long> {

	List<WorkSchedule> findByOrganizationIdOrderByNameAscIdAsc(Long organizationId);

	Optional<WorkSchedule> findByIdAndOrganizationId(Long id, Long organizationId);

}
