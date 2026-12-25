package kz.worktrack.attendance;

import java.time.Instant;
import java.util.List;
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

	@Query("""
			select r from AttendanceRecord r join r.workSession s
			where s.user.id = :userId and s.startedAt >= :start and s.startedAt < :end""")
	List<AttendanceRecord> findOfSessionsStarted(Long userId, Instant start, Instant end);

	/** Marks rejected by the server: they never belong to a session. */
	@Query("""
			select r from AttendanceRecord r join fetch r.workplace
			where r.user.id = :userId and r.workSession is null and r.recordedAt >= :start and r.recordedAt < :end
			order by r.recordedAt, r.id""")
	List<AttendanceRecord> findWithoutSession(Long userId, Instant start, Instant end);

	@Query("""
			select r from AttendanceRecord r join fetch r.user u join fetch r.workplace join fetch r.workSession
			where u.organization.id = :organizationId and r.status = NEEDS_REVIEW order by r.recordedAt, r.id""")
	List<AttendanceRecord> findNeedingReview(Long organizationId);

	/** Only the ID, so the mark itself is read after the user is locked. */
	@Query("select r.user.id from AttendanceRecord r where r.id = :id and r.user.organization.id = :organizationId")
	Optional<Long> findUserId(Long id, Long organizationId);

}
