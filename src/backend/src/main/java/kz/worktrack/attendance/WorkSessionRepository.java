package kz.worktrack.attendance;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface WorkSessionRepository extends JpaRepository<WorkSession, Long> {

	Optional<WorkSession> findByUserIdAndEndedAtIsNull(Long userId);

}
