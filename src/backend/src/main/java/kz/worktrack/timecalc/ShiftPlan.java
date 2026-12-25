package kz.worktrack.timecalc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import kz.worktrack.schedule.WorkSchedule;

/** Planned shift of one day with the rules valid at check-in. */
public record ShiftPlan(Instant start, Instant end, int breakMinutes, int gracePeriodMinutes) {

	/** Empty when there is no schedule or the local day is not a working day. */
	public static Optional<ShiftPlan> of(WorkSchedule schedule, Instant checkIn, ZoneId zone,
			int gracePeriodMinutes) {
		LocalDate day = LocalDate.ofInstant(checkIn, zone);
		if (schedule == null || !isWorkingDay(schedule, day)) {
			return Optional.empty();
		}
		return Optional.of(new ShiftPlan(day.atTime(schedule.getStartTime()).atZone(zone).toInstant(),
				day.atTime(schedule.getEndTime()).atZone(zone).toInstant(), schedule.getBreakMinutes(),
				gracePeriodMinutes));
	}

	private static boolean isWorkingDay(WorkSchedule schedule, LocalDate day) {
		for (short workingDay : schedule.getWorkingDays()) {
			if (workingDay == day.getDayOfWeek().getValue()) {
				return true;
			}
		}
		return false;
	}

}
