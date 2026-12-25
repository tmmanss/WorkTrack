package kz.worktrack.attendance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface WorkSessionRepository extends JpaRepository<WorkSession, Long> {

	Optional<WorkSession> findByUserIdAndEndedAtIsNull(Long userId);

	@Query("""
			select s from WorkSession s join fetch s.workplace
			where s.user.id = :userId and s.startedAt >= :start and s.startedAt < :end order by s.startedAt, s.id""")
	List<WorkSession> findStarted(Long userId, Instant start, Instant end);

}
