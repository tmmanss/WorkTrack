package kz.worktrack.auth;

import java.util.Optional;

import kz.worktrack.common.NotFoundException;
import kz.worktrack.schedule.WorkScheduleResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Own data of the signed-in user (FR-05, FR-11). */
@Service
@Transactional(readOnly = true)
public class ProfileService {

	private final AppUserRepository users;

	ProfileService(AppUserRepository users) {
		this.users = users;
	}

	public ProfileResponse profile(Long userId) {
		return users.findById(userId)
			.map(ProfileResponse::of)
			.orElseThrow(() -> new NotFoundException("User not found"));
	}

	public WorkScheduleResponse schedule(Long userId) {
		return users.findById(userId)
			.flatMap(user -> Optional.ofNullable(user.getWorkSchedule()))
			.map(WorkScheduleResponse::of)
			.orElseThrow(() -> new NotFoundException("No schedule is assigned"));
	}

}
