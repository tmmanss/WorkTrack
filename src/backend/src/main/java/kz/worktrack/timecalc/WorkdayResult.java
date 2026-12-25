package kz.worktrack.timecalc;

/** Result for one day in whole minutes; 0 means not late or no early leaving. */
public record WorkdayResult(long workedMinutes, long breakMinutes, long lateMinutes, long earlyLeaveMinutes) {
}
