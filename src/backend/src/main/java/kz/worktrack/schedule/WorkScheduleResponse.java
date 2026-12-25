package kz.worktrack.schedule;

import java.time.LocalTime;
import java.util.List;
import java.util.stream.IntStream;

import com.fasterxml.jackson.annotation.JsonFormat;

public record WorkScheduleResponse(Long id, String name, List<Integer> workingDays,
		@JsonFormat(pattern = "HH:mm") LocalTime startTime, @JsonFormat(pattern = "HH:mm") LocalTime endTime,
		int breakMinutes) {

	public static WorkScheduleResponse of(WorkSchedule schedule) {
		short[] days = schedule.getWorkingDays();
		return new WorkScheduleResponse(schedule.getId(), schedule.getName(),
				IntStream.range(0, days.length).mapToObj(i -> (int) days[i]).toList(), schedule.getStartTime(),
				schedule.getEndTime(), schedule.getBreakMinutes());
	}

}
