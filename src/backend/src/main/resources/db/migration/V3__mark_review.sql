-- Decisions of administrators about NEEDS_REVIEW marks (FR-20, ADR-19).
CREATE TABLE mark_review (
    id                   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    attendance_record_id bigint      NOT NULL REFERENCES attendance_record (id),
    reviewer_id          bigint      NOT NULL REFERENCES app_user (id),
    decision             varchar(20) NOT NULL CHECK (decision IN ('APPROVED', 'REJECTED')),
    comment              varchar(500) CHECK (btrim(comment) <> ''),
    counted_from         timestamptz, -- start of work confirmed by the administrator for a rejected check-in
    decided_at           timestamptz NOT NULL, -- server time
    CONSTRAINT mark_review_one_per_mark UNIQUE (attendance_record_id),
    CONSTRAINT mark_review_rejection_has_comment CHECK (decision <> 'REJECTED' OR comment IS NOT NULL),
    CONSTRAINT mark_review_counted_from_rejection CHECK (counted_from IS NULL OR decision = 'REJECTED')
);
CREATE INDEX mark_review_reviewer_idx ON mark_review (reviewer_id);

-- FALSE after a rejected check-in without a confirmed start: the session stays in the history, its time is not counted.
ALTER TABLE work_session
    ADD COLUMN counted boolean NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT work_session_not_counted_is_closed CHECK (counted OR ended_at IS NOT NULL);

CREATE INDEX attendance_record_needs_review_idx ON attendance_record (recorded_at) WHERE status = 'NEEDS_REVIEW';
