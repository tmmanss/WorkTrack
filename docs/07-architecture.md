# Architecture Description

## 1. Overview

WorkTrack consists of three software components and one database:

- **Employee mobile app** (Flutter / Dart, Android): check-in/out, schedule, history, requests.
- **Administrator web panel** (React / TypeScript): employees, workplaces, schedules, attendance, requests, reports.
- **Backend** (Java Spring Boot, one application): REST API, business logic, authentication and authorization.
- **Database** (PostgreSQL): all persistent data.

Technology choices are justified in [05-technology-comparison.md](05-technology-comparison.md).

Diagrams (editable sources in `diagrams/`, exports in `diagrams/exports/`):

| Diagram | Source | Export |
|---|---|---|
| System Context | [01-system-context.puml](/diagrams/01-system-context.puml) | ![](/diagrams/exports/01-system-context.png) |
| Use Cases | [02-use-cases.puml](/diagrams/02-use-cases.puml) | ![](/diagrams/exports/02-use-cases.png) |
| Components (draft) | [03-components.puml](/diagrams/03-components.puml) | ![](/diagrams/exports/03-components.png) |
| ER diagram (schema v3) | [04-er-diagram.puml](/diagrams/04-er-diagram.puml) | ![](/diagrams/exports/04-er-diagram.png) |
| Login, refresh, logout (sequence) | [05-auth-sequence.puml](/diagrams/05-auth-sequence.puml) | ![](/diagrams/exports/05-auth-sequence.png) |
| Check-in and check-out (sequence) | [06-check-in-out-sequence.puml](/diagrams/06-check-in-out-sequence.puml) | ![](/diagrams/exports/06-check-in-out-sequence.png) |
| Review of a mark (sequence) | [07-review-sequence.puml](/diagrams/07-review-sequence.puml) | ![](/diagrams/exports/07-review-sequence.png) |
| Deployment (prototype) | [08-deployment.puml](/diagrams/08-deployment.puml) | ![](/diagrams/exports/08-deployment.png) |
| Status of a mark (state) | [09-mark-states.puml](/diagrams/09-mark-states.puml) | ![](/diagrams/exports/09-mark-states.png) |
| Use cases of the MVP with their state | [10-mvp-use-cases.puml](/diagrams/10-mvp-use-cases.puml) | ![](/diagrams/exports/10-mvp-use-cases.png) |

## 2. Key architectural principles

1. **Server-side validation.** The mobile app only reads the location and sends it; the backend decides whether
   a mark is accepted (distance, GPS accuracy, time, duplicates). Server time is used for registration
   (FR-14 to FR-17).
2. **Uncertain location is not a violation.** The status NEEDS_REVIEW allows an administrator to decide
   (FR-15, FR-20).
3. **Single backend, shared database.** One deployable application keeps development and testing simple for an
   individual project (risk R6 in [10-project-plan.md](10-project-plan.md)).
4. **Role-based access in one place.** Spring Security checks the token and role for every request
   (FR-02, NFR-02).
5. **Minimal data collection.** Location is read only at check-in/out and, if enabled, at presence checks;
   no continuous tracking (NFR-05).
6. **Presence checks are server-initiated.** The scheduler decides when a check is needed and sends a push
   message; the app answers through the same REST API (ADR-4). Mobile OS background limits are a known risk (R7).

## 3. Data

The schema covers the core scenario (login, check-in/out, worked time). The source of truth is the Flyway
migrations [V1__core_schema.sql](/src/backend/src/main/resources/db/migration/V1__core_schema.sql),
[V2__session_shift_plan.sql](/src/backend/src/main/resources/db/migration/V2__session_shift_plan.sql) and
[V3__mark_review.sql](/src/backend/src/main/resources/db/migration/V3__mark_review.sql);
the design choices are in ADR-12, ADR-16 and ADR-19 ([05-technology-comparison.md](05-technology-comparison.md)).

| Table | Purpose | Main rules enforced by the database |
|---|---|---|
| `organization` | Organization, time zone, attendance settings (FR-03, FR-25) | Accuracy threshold above 0, grace period not negative |
| `app_user` | Employees and administrators (FR-01, FR-02, FR-04) | Email unique ignoring case; at most one current schedule (FR-10) |
| `workplace` | Workplace with geofence (FR-06, FR-07) | Valid coordinates, positive radius |
| `employee_workplace` | Assignment of employees to workplaces (FR-08) | One row per pair |
| `work_schedule` | Working days, shift and break (FR-09) | End after start, break shorter than the shift |
| `work_session` | Work interval (FR-12, FR-13) and the planned shift copied at check-in (FR-22, FR-23) | At most one open session per user (FR-17); shift plan complete or absent; a session that is not counted is closed |
| `attendance_record` | Check-in/out mark (FR-18) | Unique client request ID per user (FR-17); an accepted mark has a session (NFR-08) |
| `mark_review` | Decision about a NEEDS_REVIEW mark (FR-20) | One decision per mark; a rejection has a comment |
| `refresh_token` | Refresh tokens, hash only (ADR-9) | Unique hash |

Planned entities, not in the schema yet: PresenceCheck, AbsenceRequest.
Optional: RemoteSession, Task, Notification, ViolationRecord.
Presence check results are stored separately from check-in/out marks (FR-35).

## 4. Consistency: use cases, requirements, components

| Use case | Requirements | Main backend components |
|---|---|---|
| UC-01 Log in | FR-01, FR-02 | Security, Auth and user service |
| UC-02 View profile | FR-05 | Auth and user service |
| UC-03 View schedule | FR-11 | Workplace and schedule service |
| UC-04 Check in | FR-12, FR-14 to FR-19 | Attendance service, Workplace and schedule service |
| UC-05 Check out | FR-13, FR-14 to FR-19, FR-22 to FR-24 | Attendance service, Time calculation service |
| UC-06 View attendance history | FR-26 | Report and statistics service |
| UC-07 Submit request | FR-30 | Request service |
| UC-08 Respond to presence check | FR-33, FR-35 | Attendance service, Notification service |
| UC-09 Remote work session | FR-38 | Attendance service (extension) |
| UC-10 Manage organization and rules | FR-03, FR-25 | Auth and user service, Time calculation service |
| UC-11 Manage employees | FR-04 | Auth and user service |
| UC-12 Manage workplaces and geofences | FR-06 to FR-08 | Workplace and schedule service |
| UC-13 Manage schedules | FR-09, FR-10 | Workplace and schedule service |
| UC-14 View attendance of employees | FR-27 | Report and statistics service |
| UC-15 Review NEEDS_REVIEW marks | FR-20 | Attendance service |
| UC-16 Process requests | FR-31, FR-32 | Request service |
| UC-17 View statistics and reports | FR-28, FR-29 | Report and statistics service, Time calculation service |
| UC-18 Review possible absences and unclosed sessions | FR-21, FR-36, FR-37 | Attendance service, Presence check scheduler |
| UC-19 Run periodic presence checks | FR-33 to FR-36 | Presence check scheduler, Notification service |

Requirements not shown as separate use cases: FR-40 to FR-44 (optional extensions) will be added to the
diagrams when their implementation is planned. Non-functional requirements map to components as follows:
NFR-01 to NFR-03 to Security and controllers; NFR-08 to the repository layer (transactions);
NFR-09 to the Attendance service (distance calculation); NFR-12 to the REST controllers (OpenAPI).

## 5. REST API (implemented part)

| Endpoints | Role | Requirements |
|---|---|---|
| `/api/auth/login`, `/refresh`, `/logout` | Public | FR-01 |
| `/api/admin/workplaces` | Administrator | FR-06, FR-07 |
| `/api/admin/schedules` | Administrator | FR-09 |
| `/api/admin/employees` (also password, workplaces, schedule) | Administrator | FR-04, FR-08, FR-10 |
| `/api/admin/reviews` (list, approve, reject) | Administrator | FR-20 |
| `/api/attendance/check-in`, `/check-out`, `/current` | Employee | FR-07, FR-08, FR-12 to FR-18 |
| `/api/attendance/history` | Employee, own data only | FR-22, FR-23, FR-26 |
| `/api/me`, `/api/me/schedule` | Any signed-in user, own data only | FR-05, FR-11 |

The full description is generated by springdoc (Swagger UI, see [README](../README.md)); rules are in ADR-13 to ADR-16 and ADR-19.

## 6. Limitations

The component diagram is a draft: module boundaries inside the backend may change during implementation.
The diagrams are updated in the same pull request as the corresponding code change.