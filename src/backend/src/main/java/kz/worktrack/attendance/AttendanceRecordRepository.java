package kz.worktrack.attendance;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

	Optional<AttendanceRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

	@Query("""
			select r from AttendanceRecord r join fetch r.workSession s join fetch s.workplace
			where s.user.id = :userId and s.endedAt is null and r.type = CHECK_IN""")
	Optional<AttendanceRecord> findCheckInOfOpenSession(Long userId);

}
