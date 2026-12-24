-- Demo data for local development only (ADR-12). Applied only when db/demo is in FLYWAY_LOCATIONS.
-- The password comes from DEMO_PASSWORD and is stored as a BCrypt hash; it is never in the repository.
-- Repeatable migration: does nothing when the demo administrator already exists.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

DO $demo$
DECLARE
    -- The spaces are required: Flyway does not replace a placeholder directly after a dollar sign.
    demo_password text := btrim($pwd$ ${demo_password} $pwd$);
    org_id        bigint;
    schedule_id   bigint;
    place_id      bigint;
    employee_id   bigint;
BEGIN
    IF EXISTS (SELECT 1 FROM app_user WHERE lower(email) = 'admin@demo.example') THEN
        RETURN;
    END IF;
    IF length(demo_password) < 8 THEN
        RAISE EXCEPTION 'Demo data needs DEMO_PASSWORD with at least 8 characters';
    END IF;

    INSERT INTO organization (name) VALUES ('Demo Organization') RETURNING id INTO org_id;

    INSERT INTO work_schedule (organization_id, name, working_days, start_time, end_time, break_minutes)
    VALUES (org_id, 'Weekdays 09:00-18:00', '{1,2,3,4,5}', '09:00', '18:00', 60)
    RETURNING id INTO schedule_id;

    -- Arbitrary point in Astana, not a real office.
    INSERT INTO workplace (organization_id, name, address, latitude, longitude, radius_meters)
    VALUES (org_id, 'Demo Office', 'Astana (demo address)', 51.0900, 71.4180, 150)
    RETURNING id INTO place_id;

    INSERT INTO app_user (organization_id, email, password_hash, full_name, role)
    VALUES (org_id, 'admin@demo.example', crypt(demo_password, gen_salt('bf', 10)), 'Demo Administrator',
            'ADMINISTRATOR');

    INSERT INTO app_user (organization_id, work_schedule_id, email, password_hash, full_name, role)
    VALUES (org_id, schedule_id, 'employee@demo.example', crypt(demo_password, gen_salt('bf', 10)),
            'Demo Employee', 'EMPLOYEE')
    RETURNING id INTO employee_id;

    INSERT INTO employee_workplace (user_id, workplace_id) VALUES (employee_id, place_id);
END
$demo$;
