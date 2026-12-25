package kz.worktrack.workplace;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkplaceRepository extends JpaRepository<Workplace, Long> {

	List<Workplace> findByOrganizationIdOrderByNameAscIdAsc(Long organizationId);

	Optional<Workplace> findByIdAndOrganizationId(Long id, Long organizationId);

	List<Workplace> findByIdInAndOrganizationId(Collection<Long> ids, Long organizationId);

}
