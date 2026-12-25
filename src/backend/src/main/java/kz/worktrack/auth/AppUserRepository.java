package kz.worktrack.auth;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	/** Written with lower() to match the unique index app_user_email_key. */
	@Query("select u from AppUser u where lower(u.email) = lower(:email)")
	Optional<AppUser> findByEmail(String email);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from AppUser u where u.id = :id")
	Optional<AppUser> findByIdForUpdate(Long id);

	@Query("""
			select distinct u from AppUser u left join fetch u.workSchedule left join fetch u.workplaces
			where u.organization.id = :organizationId and u.role = EMPLOYEE order by u.fullName, u.id""")
	List<AppUser> findEmployees(Long organizationId);

	@Query("select u from AppUser u where u.id = :id and u.organization.id = :organizationId and u.role = EMPLOYEE")
	Optional<AppUser> findEmployee(Long id, Long organizationId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from AppUser u where u.id = :id and u.organization.id = :organizationId and u.role = EMPLOYEE")
	Optional<AppUser> findEmployeeForUpdate(Long id, Long organizationId);

}
