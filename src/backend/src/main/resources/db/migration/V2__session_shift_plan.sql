-- Planned shift copied into the session at check-in, so later schedule changes do not rewrite history (ADR-16).
-- All four columns are NULL when the employee had no schedule or the day was not a working day.
ALTER TABLE work_session
    ADD COLUMN shift_start          timestamptz,
    ADD COLUMN shift_end            timestamptz,
    ADD COLUMN break_minutes        integer,
    ADD COLUMN grace_period_minutes integer,
    ADD CONSTRAINT work_session_shift_plan_valid CHECK (
        num_nonnulls(shift_start, shift_end, break_minutes, grace_period_minutes) = 0
        OR (num_nonnulls(shift_start, shift_end, break_minutes, grace_period_minutes) = 4
            AND shift_end > shift_start AND break_minutes >= 0 AND grace_period_minutes >= 0));
