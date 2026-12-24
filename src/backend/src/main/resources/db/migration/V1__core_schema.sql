-- Core schema for login, check-in/out and worked time (WT-14, ADR-12).
-- Moments in time are timestamptz; schedule times are local to organization.time_zone.

CREATE TABLE organization (
    id                            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name                          varchar(200)     NOT NULL CHECK (btrim(name) <> ''),
    time_zone                     varchar(50)      NOT NULL DEFAULT 'Asia/Almaty',
    gps_accuracy_threshold_meters double precision NOT NULL DEFAULT 50
        CHECK (gps_accuracy_threshold_meters > 0 AND gps_accuracy_threshold_meters < 'Infinity'),
    grace_period_minutes          integer          NOT NULL DEFAULT 10 CHECK (grace_period_minutes >= 0),
    created_at                    timestamptz      NOT NULL DEFAULT now()
);

CREATE TABLE work_schedule (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organization_id bigint       NOT NULL REFERENCES organization (id),
    name            varchar(200) NOT NULL CHECK (btrim(name) <> ''),
    working_days    smallint[]   NOT NULL, -- ISO day numbers: 1 = Monday ... 7 = Sunday
    start_time      time         NOT NULL,
    end_time        time         NOT NULL,
    break_minutes   integer      NOT NULL DEFAULT 0 CHECK (break_minutes >= 0),
    created_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT work_schedule_days_valid
        CHECK (cardinality(working_days) BETWEEN 1 AND 7
            AND working_days <@ ARRAY [1, 2, 3, 4, 5, 6, 7]::smallint[]),
    CONSTRAINT work_schedule_end_after_start CHECK (end_time > start_time),
    CONSTRAINT work_schedule_break_fits_shift
        CHECK (end_time <= start_time OR make_interval(mins => break_minutes) < end_time - start_time)
);
CREATE INDEX work_schedule_organization_idx ON work_schedule (organization_id);

CREATE TABLE app_user (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organization_id  bigint       NOT NULL REFERENCES organization (id),
    work_schedule_id bigint REFERENCES work_schedule (id), -- one current schedule per employee (FR-10)
    email            varchar(254) NOT NULL CHECK (btrim(email) <> ''),
    password_hash    varchar(100) NOT NULL,
    full_name        varchar(200) NOT NULL CHECK (btrim(full_name) <> ''),
    role             varchar(20)  NOT NULL CHECK (role IN ('EMPLOYEE', 'ADMINISTRATOR')),
    active           boolean      NOT NULL DEFAULT true,
    created_at       timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX app_user_email_key ON app_user (lower(email));
CREATE INDEX app_user_organization_idx ON app_user (organization_id);
CREATE INDEX app_user_work_schedule_idx ON app_user (work_schedule_id);

CREATE TABLE workplace (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organization_id bigint           NOT NULL REFERENCES organization (id),
    name            varchar(200)     NOT NULL CHECK (btrim(name) <> ''),
    address         varchar(500)     NOT NULL,
    latitude        double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude       double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    radius_meters   double precision NOT NULL CHECK (radius_meters > 0 AND radius_meters < 'Infinity'),
    active          boolean          NOT NULL DEFAULT true,
    created_at      timestamptz      NOT NULL DEFAULT now()
);
CREATE INDEX workplace_organization_idx ON workplace (organization_id);

CREATE TABLE employee_workplace (
    user_id      bigint NOT NULL REFERENCES app_user (id),
    workplace_id bigint NOT NULL REFERENCES workplace (id),
    PRIMARY KEY (user_id, workplace_id)
);
CREATE INDEX employee_workplace_workplace_idx ON employee_workplace (workplace_id);

CREATE TABLE work_session (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      bigint      NOT NULL REFERENCES app_user (id),
    workplace_id bigint      NOT NULL REFERENCES workplace (id),
    started_at   timestamptz NOT NULL,
    ended_at     timestamptz, -- NULL while the session is open
    CONSTRAINT work_session_end_not_before_start CHECK (ended_at >= started_at)
);
CREATE UNIQUE INDEX work_session_one_open_per_user ON work_session (user_id) WHERE ended_at IS NULL;
CREATE INDEX work_session_user_started_idx ON work_session (user_id, started_at);

CREATE TABLE attendance_record (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           bigint           NOT NULL REFERENCES app_user (id),
    workplace_id      bigint           NOT NULL REFERENCES workplace (id),
    work_session_id   bigint REFERENCES work_session (id), -- NULL when the mark did not open or close a session
    client_request_id uuid             NOT NULL,
    type              varchar(20)      NOT NULL CHECK (type IN ('CHECK_IN', 'CHECK_OUT')),
    status            varchar(20)      NOT NULL CHECK (status IN ('ACCEPTED', 'REJECTED', 'NEEDS_REVIEW')),
    latitude          double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude         double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    accuracy_meters   double precision NOT NULL CHECK (accuracy_meters >= 0 AND accuracy_meters < 'Infinity'),
    distance_meters   double precision NOT NULL CHECK (distance_meters >= 0 AND distance_meters < 'Infinity'),
    recorded_at       timestamptz      NOT NULL, -- server time (FR-16)
    CONSTRAINT attendance_record_request_key UNIQUE (user_id, client_request_id),
    CONSTRAINT attendance_record_accepted_has_session
        CHECK (status <> 'ACCEPTED' OR work_session_id IS NOT NULL)
);
CREATE INDEX attendance_record_user_recorded_idx ON attendance_record (user_id, recorded_at);
CREATE INDEX attendance_record_session_idx ON attendance_record (work_session_id);

CREATE TABLE refresh_token (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint      NOT NULL REFERENCES app_user (id),
    token_hash varchar(64) NOT NULL UNIQUE, -- SHA-256 in hex, never the token itself (ADR-9)
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    CONSTRAINT refresh_token_expires_after_creation CHECK (expires_at > created_at)
);
CREATE INDEX refresh_token_user_idx ON refresh_token (user_id);
