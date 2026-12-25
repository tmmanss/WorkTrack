package kz.worktrack.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Query("select t.user.id from RefreshToken t where t.tokenHash = :tokenHash")
	Optional<Long> findUserIdByTokenHash(String tokenHash);

	@Modifying
	@Query("delete from RefreshToken t where t.user.id = :userId")
	void deleteAllOfUser(Long userId);

	@Modifying
	@Query("delete from RefreshToken t where t.user.id = :userId and t.expiresAt <= :now")
	void deleteExpired(Long userId, Instant now);

}
