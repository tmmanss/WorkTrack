package kz.worktrack.timecalc;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Worked time, lateness and early leaving of one day (FR-22, FR-23, rules in ADR-16). */
public final class WorkdayCalculator {

	private WorkdayCalculator() {
	}

	/**
	 * @param intervals sessions of the day in order of their start, at least one
	 * @param plan planned shift, or null when there is none
	 */
	public static WorkdayResult calculate(List<WorkInterval> intervals, ShiftPlan plan) {
		Duration presence = intervals.stream().map(WorkInterval::duration).reduce(Duration.ZERO, Duration::plus);
		if (plan == null) {
			return new WorkdayResult(presence.toMinutes(), 0, 0, 0);
		}
		Duration deducted = breakToDeduct(presence, pauses(intervals), plan);
		return new WorkdayResult(presence.minus(deducted).toMinutes(), deducted.toMinutes(),
				late(intervals.getFirst().start(), plan), earlyLeave(intervals.getLast(), plan));
	}

	/**
	 * The break is taken only from time beyond half of the shift, so a short day loses nothing.
	 * Pauses that the employee marked by check-out and check-in already count as a break.
	 */
	private static Duration breakToDeduct(Duration presence, Duration pauses, ShiftPlan plan) {
		Duration remainingBreak = notNegative(Duration.ofMinutes(plan.breakMinutes()).minus(pauses));
		Duration beyondHalfShift = notNegative(presence.minus(Duration.between(plan.start(), plan.end()).dividedBy(2)));
		return remainingBreak.compareTo(beyondHalfShift) < 0 ? remainingBreak : beyondHalfShift;
	}

	private static Duration pauses(List<WorkInterval> intervals) {
		Duration total = Duration.ZERO;
		for (int i = 1; i < intervals.size(); i++) {
			total = total.plus(Duration.between(intervals.get(i - 1).end(), intervals.get(i).start()));
		}
		return total;
	}

	private static long late(Instant arrival, ShiftPlan plan) {
		return beyondGracePeriod(ChronoUnit.MINUTES.between(plan.start(), toMinute(arrival)), plan);
	}

	private static long earlyLeave(WorkInterval last, ShiftPlan plan) {
		return last.isOpen() ? 0
				: beyondGracePeriod(ChronoUnit.MINUTES.between(toMinute(last.end()), plan.end()), plan);
	}

	/** Within the grace period the result is 0, beyond it the full difference counts, at most the whole shift. */
	private static long beyondGracePeriod(long minutes, ShiftPlan plan) {
		long shiftMinutes = Duration.between(plan.start(), plan.end()).toMinutes();
		return minutes > plan.gracePeriodMinutes() ? Math.min(minutes, shiftMinutes) : 0;
	}

	/** Seconds are dropped, so the result matches the times that people see. */
	private static Instant toMinute(Instant time) {
		return time.truncatedTo(ChronoUnit.MINUTES);
	}

	private static Duration notNegative(Duration duration) {
		return duration.isNegative() ? Duration.ZERO : duration;
	}

}
