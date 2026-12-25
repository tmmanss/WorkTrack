# Technology Comparison (Architecture Decision Records)

## 1. Method

Five key technical decisions are compared. For each decision, 3 alternatives are evaluated against criteria
derived from the requirements in [06-requirements.md](06-requirements.md).

Rating scale: **+** fits well, **~** fits with limitations, **−** fits poorly.
Ratings are the author's engineering judgement based on the official documentation of the technologies and
the project constraints (individual project, limited time, Android as the target platform, server-side validation).
They are not benchmark results.

Project constraints that influence all decisions:
- one developer, three client/server components (risk R6 in [10-project-plan.md](10-project-plan.md));
- the MVP has priority over optional features (risk R2);
- critical logic (geofence validation, time calculation, access control) must be on the server (FR-14, FR-16, NFR-02);
- location data is personal data and must be minimized (NFR-05).

---

## 2. ADR-1: Mobile client

**Context.** The employee app must get device location with accuracy (FR-12 to FR-15), work with unstable GPS and
network (FR-19), and optionally use biometrics and detect mock location (FR-40, FR-41).

| Criterion (related requirements) | Flutter (Dart) | React Native (TypeScript) | Native Android (Kotlin) |
|---|---|---|---|
| Access to location with accuracy, biometrics, mock-location flag (FR-14, FR-15, FR-40, FR-41) | + mature plugins (e.g. geolocator, local_auth) | + mature libraries, some via native modules | + direct platform API, no wrappers |
| Development effort for one developer (R2, R6) | + one codebase, hot reload, rich built-in widgets | + one codebase, hot reload | ~ more boilerplate; each platform separately |
| UI quality and speed of building screens (NFR-10) | + consistent UI from one widget set | ~ native components, differences between platforms | + native look, more code for each screen |
| Cross-platform potential (NFR-11, future iOS) | + Android and iOS from one codebase | + Android and iOS from one codebase | − Android only |
| Code sharing with the web panel | − different language (Dart vs TypeScript) | + same language as React panel | − different language |
| Maturity and documentation | + | + | + |

**Decision: Flutter.**
**Rationale:** one codebase with a rich set of ready UI components lets one developer build the required screens
(login, check-in/out, history, requests) quickly; the plugins cover all device functions needed by the requirements.
iOS is out of scope for now, but Flutter keeps the option open. My prior experience with Flutter and Dart makes this choice practical, as I can develop the mobile application faster and use my existing skills.
**Trade-offs:** React Native would share TypeScript with the web panel; this advantage is accepted as lost.
Mock-location and integrity checks depend on the platform and do not guarantee protection (see section 6 of the requirements).

---

## 3. ADR-2: Backend platform

**Context.** The backend implements business logic (geofence validation, work sessions, calculation, scheduled presence checks),
authentication and role-based access (FR-01, FR-02, FR-14 to FR-17, FR-22 to FR-24, FR-33 to FR-36, NFR-01, NFR-02, NFR-08).

| Criterion (related requirements) | Java Spring Boot | NestJS (TypeScript) | Django + DRF (Python) |
|---|---|---|---|
| Security: authentication, roles, password hashing (NFR-01, NFR-02) | + Spring Security with role-based access and BCrypt out of the box | ~ Passport/guards, more manual assembly | + built-in auth, permissions need extra setup for JWT |
| Transactions and data integrity (NFR-08) | + declarative transactions (`@Transactional`) | ~ depends on ORM used | + atomic transactions in ORM |
| Relational data model and constraints (FR-18, NFR-08) | + Spring Data JPA, migrations via Flyway/Liquibase | ~ TypeORM/Prisma | + Django ORM and migrations |
| Scheduled tasks for presence checks (FR-33, FR-34) | + `@Scheduled`, Quartz | + schedule module | ~ Celery or similar, extra infrastructure |
| Testing of critical logic (NFR-09, NFR-12) | + JUnit, Mockito, Spring test support | + Jest | + pytest / Django tests |
| API documentation (NFR-12) | + springdoc-openapi | + @nestjs/swagger | + drf-spectacular |
| Strict typing and maintainability | + static typing | + static typing | ~ dynamic typing |
| Development speed | ~ more verbose | + | + |

**Decision: Java Spring Boot** (Spring Data JPA, Spring Security).
**Rationale:** the strongest fit for the security and data integrity requirements (role-based access, hashed passwords,
transactions), static typing for the calculation and validation logic, and a mature scheduling mechanism for presence checks.
It also matches the architecture of the project description (single backend application with a shared database).
Although I have limited experience with Java and Spring Boot, my programming background will help me understand the backend structure and implement the required business logic, authentication, and database operations.
**Trade-offs:** more boilerplate and slower start than NestJS or Django. Mitigation: use Spring Initializr, keep a single
backend application (no microservices).

---

## 4. ADR-3: Data storage

**Context.** Data is strongly relational: users, organizations, workplaces, schedules, work sessions, presence checks,
requests (FR-03 to FR-11, FR-18, FR-30 to FR-37). Marks and sessions must be saved atomically (NFR-08).
Reports aggregate data by day, week and month (FR-28).

| Criterion (related requirements) | PostgreSQL | MySQL | MongoDB |
|---|---|---|---|
| Relational model, foreign keys, constraints (NFR-08) | + | + | − document model, no enforced relations |
| Transactions across several tables (NFR-08) | + | + | ~ supported, less natural for this model |
| Aggregation for reports (FR-28) | + SQL, window functions, date functions | + SQL | ~ aggregation pipeline, harder joins |
| Geospatial support (FR-14, optional) | + PostGIS extension if needed | ~ built-in spatial functions, fewer features | ~ geospatial indexes |
| Time zone and timestamp handling (FR-16) | + `timestamptz` | ~ more limited time zone behaviour | ~ |
| Integration with Spring Data JPA | + | + | ~ separate Spring Data MongoDB module |
| Open source, free, easy local setup | + | + | + |

**Decision: PostgreSQL.**
**Rationale:** the data is relational and requires constraints and transactions; SQL fits attendance reports well;
`timestamptz` suits server-side time registration. PostGIS is **not required** for the MVP: distance to the workplace
is calculated in the application with a spherical (Haversine) formula, which is enough for geofence radii of tens or hundreds
of meters; the accuracy requirement NFR-09 (error below 1 m) is checked by unit tests with reference coordinates.
PostGIS stays as an option if spatial queries become necessary.
**Trade-offs:** MongoDB would be more flexible for changing schemas, but integrity is more important here.

---

## 5. ADR-4: Interaction between components

**Context.** The mobile app and the web panel communicate with one backend. Main operations are request-response
(check-in, check-out, CRUD, reports). Notifications and periodic presence checks (FR-33, FR-42, FR-38) are optional.

| Criterion (related requirements) | REST (JSON over HTTPS) | GraphQL | WebSocket (or gRPC) |
|---|---|---|---|
| Fit for request-response operations (FR-12, FR-13, CRUD) | + | + | ~ possible but unnecessary |
| Integration with Spring Security (NFR-02) | + standard, per-endpoint role rules | ~ extra security configuration per field/resolver | ~ separate configuration |
| Simplicity and support in Flutter and React | + | ~ more setup on both clients | ~ |
| API documentation and testing (NFR-12) | + OpenAPI | ~ schema introspection | ~ |
| Idempotency and duplicate protection (FR-17) | + simple (unique request key, HTTP semantics) | ~ | ~ |
| Real-time updates (optional) | − | ~ subscriptions | + |

**Decision: REST API with JSON over HTTPS, documented with OpenAPI; JWT in the Authorization header.**
**Rationale:** the system is built on request-response operations; REST integrates directly with Spring Security,
is simple to test and document, and supports duplicate protection through a unique request identifier.
Presence check requests (FR-33) and Work Check (FR-38) are initiated by the server through push notifications
(e.g. Firebase Cloud Messaging) and answered through the same REST API. This keeps one communication style.
**Trade-offs:** no real-time updates in the web panel; the administrator refreshes the page or polling is used.
If live updates become necessary, WebSocket can be added for that single feature.

---

## 6. ADR-5: Administrator web panel

**Context.** Tables with filters (attendance, employees), forms (workplace with radius, schedules, requests),
simple statistics (FR-27, FR-28, FR-06, FR-09, FR-31). Runs in current Chrome and Edge (NFR-11).

| Criterion | React + TypeScript | Angular | Vue 3 + TypeScript |
|---|---|---|---|
| Ecosystem of table, form and map components | + | + | ~ |
| Learning curve and development speed for one developer | + | ~ steeper, more structure | + |
| Static typing | + TypeScript | + TypeScript | + optional TypeScript |
| Integration with REST and JWT | + | + | + |
| Community and documentation | + | + | + |

**Decision: React + TypeScript.**
**Rationale:** the largest ecosystem of ready components (tables, forms, maps for choosing workplace coordinates),
a low entry barrier and strict typing of API data with TypeScript. My experience with Flutter has helped me understand component-based UI development and API integration, which will be useful when learning React and building the administrator web panel.
**Trade-offs:** the web panel is kept minimal (risk R6); UI libraries are used instead of custom components.

---

## 7. Summary of decisions

| # | Area | Decision | Rejected alternatives | Main related requirements |
|---|---|---|---|---|
| ADR-1 | Mobile client | Flutter (Dart) | React Native, Kotlin | FR-12 to FR-19, FR-40, FR-41, NFR-10, NFR-11 |
| ADR-2 | Backend | Java Spring Boot | NestJS, Django | FR-14 to FR-17, FR-33 to FR-36, NFR-01, NFR-02, NFR-08 |
| ADR-3 | Data storage | PostgreSQL | MySQL, MongoDB | NFR-08, FR-28, FR-16 |
| ADR-4 | Interaction | REST + JSON, OpenAPI, JWT | GraphQL, WebSocket/gRPC | NFR-02, NFR-12, FR-17 |
| ADR-5 | Web panel | React + TypeScript | Angular, Vue | FR-27, FR-28, NFR-11 |
| ADR-6 | Backend build and runtime | Maven, Java 21 LTS | Gradle (Groovy / Kotlin DSL), Java 25 | NFR-13 |
| ADR-7 | Database migrations | Flyway | Liquibase, Hibernate `ddl-auto` | NFR-08, NFR-13 |
| ADR-8 | Backend structure and tests | Package by feature, Testcontainers, code-first OpenAPI | Package by layer, H2, contract-first | NFR-08, NFR-09, NFR-12 |
| ADR-9 | Authentication tokens | Access JWT 15 min, rotating refresh token 14 days | Long-lived JWT only, server sessions | FR-01, FR-04, NFR-01, NFR-02 |
| ADR-10 | Web panel tooling | Vite, Ant Design, TanStack Query, React Router, Leaflet + OSM | CRA/Next.js, MUI, plain `fetch` state, Google Maps | FR-06, FR-27, NFR-11 |
| ADR-11 | Mobile app libraries | Riverpod, dio, flutter_secure_storage, geolocator, go_router | Provider, BLoC, `http` | FR-12 to FR-19, NFR-05, NFR-10 |
| ADR-12 | Database schema v1 | Settings as `organization` columns, integrity rules in the database, opt-in demo data | Settings table, checks only in Java, demo data as `V2` | FR-10, FR-17, FR-25, NFR-04, NFR-08 |
| ADR-13 | Authentication implementation | Spring Security resource server (HS256), all sessions closed on refresh token reuse, RFC 9457 errors | jjwt, RS256, plain 401 on reuse, own error format | FR-01, FR-02, NFR-01 to NFR-03 |
| ADR-14 | Admin and profile API | Organization taken from the token, deactivation instead of deletion, Swagger UI off by default | Organization ID in the URL, physical deletion, Swagger UI always on | FR-04 to FR-11, NFR-02, NFR-03, NFR-12 |
| ADR-15 | Check-in/out rules | Ellipsoid-based distance, NEEDS_REVIEW opens and closes a session, server chooses the workplace | Haversine, PostGIS, session only after review, workplace chosen in the app | FR-07, FR-08, FR-12 to FR-18, NFR-08, NFR-09 |
| ADR-16 | Worked time | Break deducted beyond half of the shift, planned shift copied into the session | Break never or always deducted, calculation by the current schedule | FR-22, FR-23, FR-25, FR-26 |
| ADR-17 | Mobile session and texts | One shared token refresh, session kept without a network, employees only, English texts in one file | Refresh per request, logout on any error, localization files now | FR-01, FR-05, FR-11, FR-19, NFR-04 |
| ADR-18 | Check-in screen and location reading | One foreground reading per mark, precise location required, manual retry with the same request ID | Reading in advance, approximate location, saved queue | FR-12, FR-13, FR-17, FR-19, NFR-05, NFR-10 |
| ADR-19 | Review of NEEDS_REVIEW marks | One final decision per mark; a rejected check-out keeps the time; a rejected check-in counts from a confirmed start or not at all | Session dropped after any rejection, session never changed | FR-20, FR-22, FR-23, FR-26 |

## 8. Risks of the chosen stack

Three different stacks for one developer (R6). Mitigation: backend and mobile app first, minimal web panel,
one API contract (OpenAPI) shared by both clients. Decisions are reviewed if a stack blocks the MVP.
---

## 9. Implementation-level decisions (ADR-6 to ADR-19)

These decisions fix tooling and libraries so that the implementation stays consistent between work
sessions. Ratings use the same scale and method as section 1 (engineering judgement, not benchmarks).
Exact library versions are pinned in the build files when each project is created.

### ADR-6: Backend build tool and Java version

**Status:** Accepted, 2026-12-25.
**Context.** One developer with limited Java experience; the backend must be reproducible from the README (NFR-13).

| Criterion | Maven | Gradle (Groovy / Kotlin DSL) |
|---|---|---|
| Simplicity for a Java beginner | + declarative `pom.xml`, one standard layout | ~ build scripts are code, more ways to do one thing |
| Documentation and Spring guides | + used in most Spring guides and Initializr default examples | + also supported by Initializr |
| Build speed | ~ | + incremental builds, build cache |

**Decision:** Maven (with the Maven Wrapper `mvnw`), Java 21 LTS, the current stable Spring Boot release from
Spring Initializr at project creation, pinned in `pom.xml`.
**Rationale:** the project is small, so Gradle's speed advantage matters less than a predictable, declarative build.
Java 21 is an LTS release with broad support in libraries, IDEs and tutorials; Java 25 (newer LTS) was considered,
but its newer features are not needed and fewer learning materials target it.
**Trade-offs:** slower builds than Gradle; upgrading Java later is a separate decision.

### ADR-7: Database migrations

**Status:** Accepted, 2026-12-25.
**Context.** The schema must be versioned and reproducible (NFR-08, NFR-13); ER diagram and schema are a Pre-Defense 2 deliverable.

| Criterion | Flyway | Liquibase | Hibernate `ddl-auto=update` |
|---|---|---|---|
| Plain SQL migrations (full PostgreSQL features: constraints, `timestamptz`) | + | ~ XML/YAML changelogs, SQL possible | − schema generated from entities |
| Simplicity | + versioned files `V1__...sql` | ~ more concepts | + but uncontrolled |
| Reproducible, reviewable schema history | + | + | − |

**Decision:** Flyway with plain SQL migrations in `src/main/resources/db/migration`; Hibernate runs with `ddl-auto=validate`.
**Trade-offs:** no automatic rollback scripts; mistakes are fixed with a new migration, applied migrations are never edited.

### ADR-8: Backend code structure, test database and API documentation

**Status:** Accepted, 2026-12-25.
**Context.** Modules from [07-architecture.md](07-architecture.md); unit and integration tests for critical logic (NFR-09, NFR-12); one API contract for both clients.

| Option | Chosen | Alternative | Reason |
|---|---|---|---|
| Package structure | By feature (`auth`, `organization`, `workplace`, `schedule`, `attendance`, `timecalc`, `report`), layers inside each | By layer (`controller`, `service`, `repository`) | Matches the components in docs/07; a feature can be read and tested in one place |
| Integration test database | PostgreSQL in Testcontainers | H2 in memory | H2 differs from PostgreSQL (e.g. `timestamptz`, constraints); tests must use the real engine |
| OpenAPI | Code-first with springdoc-openapi | Contract-first (spec written by hand, code generated) | Less work for one developer; the generated spec is exported and used to generate web types (ADR-10) |

**Trade-offs:** Testcontainers needs Docker on the development machine; code-first means the spec follows the code, so API changes are reviewed in PRs.

### ADR-9: Authentication tokens

**Status:** Accepted, 2026-12-25. To be reviewed by the threat model (Pre-Defense 2).
**Context.** Login returns a token (FR-01); a deactivated employee must lose access (FR-04); role checks on the server (NFR-02).

| Criterion | Short access JWT + rotating refresh token | Long-lived access JWT only | Server-side sessions |
|---|---|---|---|
| Deactivation takes effect quickly (FR-04) | + within the access token lifetime; refresh is checked against the database | − token valid until expiry | + |
| Fits stateless REST and mobile clients (ADR-4) | + | + | ~ cookies and session store |
| Implementation effort | ~ refresh endpoint and token table | + | ~ |

**Decision:**
- Access token: JWT, lifetime 15 minutes, sent in the `Authorization: Bearer` header; contains user ID, organization ID and role.
- Refresh token: random opaque value, lifetime 14 days, stored in the database only as a hash, rotated on every use
  (the old one is revoked); refresh is refused for deactivated users; logout revokes it.
- Storage: mobile app in `flutter_secure_storage`; web panel keeps the access token in memory and receives the
  refresh token in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie limited to the refresh endpoint path.
- Lifetimes are configuration values, not constants.

**Rationale:** 15 minutes limits the damage of a stolen access token and the delay of deactivation; 14 days lets an
employee use the app for two weeks of shifts without logging in again.
**Trade-offs:** an extra table and endpoint; the cookie needs CORS with credentials for the web panel.

### ADR-10: Web panel tooling and libraries

**Status:** Accepted, 2026-12-25.
**Context.** Minimal admin panel (R6): tables with filters, forms, a map to choose workplace coordinates (FR-06, FR-27, FR-28); Chrome and Edge (NFR-11); no secrets in the bundle (NFR-04).

| Need | Decision | Alternatives considered | Reason |
|---|---|---|---|
| Build tool | Vite (React + TypeScript template) | Create React App (no longer maintained), Next.js | Single-page admin panel, no server rendering needed |
| UI components | Ant Design | MUI | Ready admin-oriented table, form, date and filter components |
| Server state | TanStack Query | Plain `fetch` + `useState`, Redux Toolkit | Caching, loading and error states, refetch without custom code |
| Routing | React Router | TanStack Router | Most common, enough for a small panel |
| Map | Leaflet (react-leaflet) with OpenStreetMap tiles | Google Maps, Mapbox | No API key needed; attribution is shown as required by OSM |
| API types | Generated from the backend OpenAPI spec (openapi-typescript) | Hand-written types | Types stay in sync with ADR-8 |
| Tests | Vitest + React Testing Library; Playwright for e2e later | Jest, Cypress | Native to Vite; Playwright runs Chrome and Edge |

**Trade-offs:** Ant Design gives a fixed visual style; customisation is kept minimal.

### ADR-11: Mobile app libraries and state management

**Status:** Accepted, 2026-12-25.
**Context.** Check-in/out with location and accuracy (FR-12 to FR-15), clear GPS and network errors (FR-19),
at most 3 taps (NFR-10), no continuous tracking (NFR-05).

| Criterion | Riverpod | Provider | BLoC |
|---|---|---|---|
| Testability (override dependencies in tests) | + provider overrides | ~ | + |
| Boilerplate | + small | + smallest | − events and states for every feature |
| Async state (loading, error, data) | + `AsyncValue` built in | ~ manual | + |
| Learning effort (student knows Flutter) | ~ new concepts | + | ~ |

**Decision:** Riverpod (without code generation at the start), dio as HTTP client (interceptor for tokens and refresh),
flutter_secure_storage for tokens, geolocator for location and accuracy, go_router for navigation.
Minimum Android SDK: the Flutter default at project creation unless a library requires more.
**No persistent offline queue in the MVP:** registration time is server time (FR-16), so a mark sent hours later
would be wrong. FR-19 is met by keeping the pending action on screen with a clear error and a retry button that
reuses the same request ID (FR-17).
**Trade-offs:** Riverpod has more concepts than Provider; Provider stays a fallback if Riverpod slows down development.
Background execution and push for presence checks are decided after the Android background location spike.

### ADR-12: Database schema v1 and demo data

**Status:** Accepted, 2026-12-25.
**Context.** Schema for the core scenario (login, check-in/out, worked time); marks must be consistent and free of
duplicates (FR-17, NFR-08), thresholds belong to the organization (FR-25), no passwords in the repository (NFR-04).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| Organization settings (accuracy threshold, grace period) | + Columns in `organization` | ~ Separate settings table | Few settings, always 1:1, no extra join |
| Integrity rules (one open session, unique request ID, value ranges) | + Constraints in PostgreSQL, repeated in services for clear errors | − Checks only in Java | Two parallel requests can both pass a check in Java |
| Assigned schedule | + `app_user.work_schedule_id` | ~ Assignment table with periods | One current schedule per employee (FR-10) without extra rules |
| Working days | + `smallint[]` with ISO day numbers | ~ Seven boolean columns, child table | One value, checked by a constraint |
| Primary keys | + `bigint` identity | ~ UUID | Simple; access is checked on the server, not hidden by IDs |
| Demo data | + Repeatable migration in `db/demo`, enabled by `FLYWAY_LOCATIONS` | − `V2` in `db/migration` | `V2` would create known accounts in every database |
| Demo password | + `DEMO_PASSWORD` from `.env`, hashed by `pgcrypto` (BCrypt) | − Hash in the repository | No password or hash in git (NFR-04) |

**Decision:** the "Chosen" column. Defaults: accuracy threshold 50 m (as in [09-verification-plan.md](09-verification-plan.md)),
grace period 10 minutes, time zone `Asia/Almaty`; all are stored per organization.
**Trade-offs:** a database created with demo data cannot be started without `db/demo` (Flyway validation), which also
keeps demo accounts from being carried over unnoticed; no history of schedule assignments, so recalculating an old session uses the current schedule; night
shifts across midnight are not supported (FR-09 requires the end after the start). That records of one user belong to
the same organization is checked in services, not by the database.

### ADR-13: Authentication implementation

**Status:** Accepted, 2026-12-25. Details of ADR-9; to be reviewed by the threat model (Pre-Defense 2).
**Context.** ADR-9 fixes the token model. Open points: library, signing, reaction to a reused refresh token, error format
(FR-01, FR-02, NFR-01 to NFR-03).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| JWT library | + Spring Security OAuth2 resource server (Nimbus) | ~ jjwt with an own filter | Token checks are framework code, no own security filter |
| Signature | + HS256, one secret from `JWT_SECRET` | ~ RS256 key pair | The same server issues and checks tokens |
| Revoked refresh token used again | + Close all sessions of the user | − Only 401 | It may be stolen; a thief who refreshed first would keep access (student's decision, 2026-12-25) |
| Parallel refresh | + Lock on the user row | − No lock | Two requests could both rotate the same token |
| Error format | + Problem details (RFC 9457), built into Spring | ~ Own format | Standard; validation errors are listed in `errors` |
| Admin access | + URL rule: `/api/admin/**` needs ADMINISTRATOR, everything else needs a token | ~ Annotation on every method | A new endpoint is closed by default |

**Decision:** the "Chosen" column. A rotated token is kept as revoked until it expires; logout deletes the token and a reuse
deletes all tokens of the user, so old tokens cannot close sessions opened later. The backend does not start if
`JWT_SECRET` is missing, shorter than 32 bytes or still the placeholder.
**Trade-offs:** if the network fails during a refresh, the client may retry with an already used token and the user has to log
in again; clients must not send parallel refresh requests. An access token of a deactivated user or a closed session works
until it expires (at most 15 minutes, ADR-9). Login attempts are not limited yet (SV-09, separate task). The refresh cookie
for the web panel (ADR-9) is added together with the panel.

### ADR-14: Admin and profile API

**Status:** Accepted, 2026-12-25.
**Context.** Administrators manage workplaces, schedules and employees of their organization (FR-04, FR-06 to FR-10);
an employee reads only their own data (FR-05, FR-11); the API is documented (NFR-12).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| Organization of the caller | + Claim of the access token | − ID in the URL or body | Request data cannot open another organization; foreign IDs return 404 |
| Removing workplaces and employees | + Deactivate and activate | − Delete | Attendance history refers to them |
| Accounts managed here | + Only employees | ~ Administrators too | An administrator cannot lock out themselves or another administrator |
| Employee password | + Set by the administrator, 8 to 72 characters | ~ Invitation by email | No mail service in the MVP; 72 bytes is the BCrypt limit |
| Assignments | + `PUT` with the full new value | ~ Separate add and remove calls | Repeating the request gives the same result |
| API documentation | + springdoc 3.1, enabled by `OPENAPI_ENABLED` | ~ Always on | The description of admin endpoints is not public by default |

**Decision:** the "Chosen" column. Deactivation and password reset delete all refresh tokens of the employee.
Errors: 400 with the field name in `errors`, 404 for unknown or foreign objects, 409 for an email that is already used.
**Trade-offs:** lists have no paging, which is enough for the size of one organization in the MVP. An employee cannot change
the password set by the administrator yet. Changing a shared schedule affects every employee who has it. An inactive
workplace can still be assigned; check-in to it is refused (FR-07, WT-17).

### ADR-15: Check-in and check-out rules, distance formula

**Status:** Accepted, 2026-12-25 (student's decision). Supersedes the Haversine formula named in ADR-3; the rest of ADR-3 stays.
**Context.** The server decides about every mark (FR-12 to FR-18). NFR-09 allows a distance error below 1 m, and the
supervisor noted that a spherical formula exceeds it at larger distances (SV-03).

Largest error against reference geodesics (geographiclib 2.1, WGS84; 60 pairs near Astana and Almaty, script
`tests/experiments/geodesic_reference.py`):

| Distance | Haversine | Chosen formula |
|---|---|---|
| 100 m | 0.31 m | below 0.001 m |
| 200 m | 0.63 m | below 0.001 m |
| 500 m | 1.57 m | below 0.001 m |

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| Distance | + Straight line between Earth-centred WGS84 coordinates, corrected for curvature | − Haversine; ~ PostGIS | Meets NFR-09 up to 500 m; a few lines of code, no database extension |
| Session for a NEEDS_REVIEW mark | + Opened and closed as usual, the mark keeps its status | − Only after the review | Poor GPS must not take away working time; the review (FR-20) comes later |
| REJECTED mark | + Stored, the session does not change | ~ Not stored | FR-18; the employee can try again |
| Workplace at check-in | + Server: assigned active workplace whose zone border is closest | ~ Chosen in the app | Fewer taps (NFR-10); works for overlapping zones of different size |
| Workplace at check-out | + Workplace of the open session | ~ Any assigned workplace | A session belongs to one workplace; it can be closed even if the workplace was deactivated |
| Accuracy 0 | + NEEDS_REVIEW | − Treated as perfect | A real measurement always has an error, so 0 means unknown |
| Repeated request | + Same request ID returns the saved result | ~ 409 | The app can safely retry after a network error (FR-19) |
| Parallel requests | + Lock on the user row, unique constraints as a second barrier | − Check only | Two requests could both open a session |

**Decision:** the "Chosen" column; the status follows policy P1 from [09-verification-plan.md](09-verification-plan.md).
**Trade-offs:** until FR-20 is implemented, NEEDS_REVIEW marks stay in this status. An employee who moves to another workplace
during the day has to check out at the first one. A false location from the device is not detected (requirements, section 5).

### ADR-16: Worked time calculation

**Status:** Accepted, 2026-12-25 (student's decision). Replaces the trade-off in ADR-12 that old sessions are recalculated by the
current schedule.
**Context.** Worked time, lateness and early leaving per day (FR-22, FR-23), shown in the history (FR-26). A schedule has
only the length of the break, not its time (FR-09).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| Break | + Deducted from time beyond half of the shift | − Always in full; − never | A short day loses nothing, a full day shows 8 hours instead of 9 |
| Break marked by the employee | + Pauses between sessions count towards the break | − Ignored | The same lunch is not deducted twice |
| Choice of the administrator | + `breakMinutes` of the schedule: above 0 is deducted, 0 means employees mark the break themselves | ~ Separate setting | No extra setting in the MVP; finer rules are postponed until after the MVP |
| Schedule changed later | + Shift, break and grace period are copied into the session at check-in (migration `V2`) | − Current schedule | Past lateness does not change |
| Grace period | + Within it 0, beyond it the full difference | ~ Difference minus the grace period | FR-23; arrival at 09:11 for 09:00 is 11 minutes late |
| Day of a session | + Local day of check-in in the organization time zone | ~ Split at midnight | Night shifts are not in the MVP (ADR-12) |

**Decision:** the "Chosen" column. Example for 09:00 to 18:00 with a 60-minute break: 9 h present gives 8 h, 5 h gives 4.5 h, 2 h
gives 2 h. Lateness uses the first check-in of the day, early leaving the last check-out; seconds are
dropped and neither value exceeds the length of the shift. Without a
schedule or on a day off only the presence is counted. Sessions with NEEDS_REVIEW marks are counted and flagged; an open
session is shown but not counted.
**Trade-offs:** if the break is 0 and an employee does not mark lunch, it counts as worked time. A forgotten check-out leaves the
session open and uncounted until it is closed (FR-21, priority Should).

### ADR-17: Mobile session, server address and texts

**Status:** Accepted, 2026-12-25. Details of ADR-9 and ADR-11 for the mobile app; the language is the student's decision.
**Context.** The app keeps the user signed in (FR-01), shows clear errors (FR-19) and stores no secrets in the repository
(NFR-04). The server closes all sessions when a refresh token is used twice (ADR-13).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| Token refresh | + One refresh shared by all waiting requests, each request is repeated once | − Refresh per request | Parallel refreshes would close every session of the user |
| Token storage | + One encrypted entry with both tokens, Android backup off | ~ Two entries | The pair is always replaced together and does not leave the device |
| No network at start or during a refresh | + Session is kept, error with a retry button | − Logout | A weak connection must not force a new login |
| Administrator account | + Refused after the role check, nothing is saved | ~ Allowed with an empty app | Administrators use the web panel |
| Server address | + `--dart-define=API_BASE_URL`, default is the emulator host | ~ Setting in the app | Users do not need it; no address in the code of a release |
| HTTP without TLS | + Only in the debug build | − Everywhere | Passwords and locations must be encrypted outside local development |
| Texts | + English, all in `strings.dart` | ~ Localization files (ARB) now | Matches the prototype; Russian and Kazakh can be added later |
| Riverpod version | + 2.6, resolved by pub for Flutter 3.41.5 | ~ 3.x | 3.x needs a newer Flutter SDK; the update is a separate change |

**Decision:** the "Chosen" column.
**Trade-offs:** if the app is closed exactly during a refresh, the new token can be lost and the user logs in again. After a logout
without a network the refresh token stays valid on the server until it expires (at most 14 days), but the device no longer has it.

### ADR-18: Check-in screen and location reading

**Status:** Accepted, 2026-12-25. Details of ADR-11 and ADR-15 for the mobile app.
**Context.** An employee checks in and out with few taps (FR-12, FR-13, NFR-10). Location is collected only for a mark
(NFR-05), and an error must not lose the action (FR-19) or create a second mark (FR-17).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| When location is read | + Once, after the button is pressed | − In advance, to show "Inside work zone" as in the prototype | NFR-05; the server decides about the zone |
| Permission | + "While using the app", asked at the first mark | − Background location | Background access is not needed for a mark |
| Approximate location | + The app asks for the precise one | ~ Send it anyway | Its error is larger than a work zone, the mark would always need a review |
| Time limit | + 20 seconds, then a message with a retry | − Wait without a limit | The employee sees what to do next |
| Retry | + By the employee, same request ID, new position | − Automatic sending from a saved queue | No offline queue (ADR-11); the server time at arrival is the mark time (FR-16) |
| Request ID after a refusal (rejected mark, conflict) | + New ID for the next press | − Same ID | The same ID would return the old result |
| Timer | + Session start from the server, corrected by the server clock | − Device time only | A wrong clock on the phone must not change the shown time |
| Libraries | + geolocator 14.1, uuid 4.7 | ~ Own platform code | geolocator is fixed by ADR-11 |

**Decision:** the "Chosen" column. The 20-second limit is an initial value [UNVERIFIED]; it is checked in the GPS accuracy task.
**Trade-offs:** an unsent mark is kept only while the app is running; after a restart the employee presses the button again and the
server state is shown first. The prototype text "Your check-in is saved" is replaced by "not confirmed yet", because nothing is saved
on the phone. On phones with Google services the system can ask to turn on Location Accuracy; the app does not control this dialog.

### ADR-19: Review of NEEDS_REVIEW marks

**Status:** Accepted, 2026-12-25 (student's decision about the effect on worked time). Extends ADR-15 and ADR-16.
**Context.** NEEDS_REVIEW marks already open and close sessions (ADR-15). An administrator approves or rejects them with a comment,
the decision is saved with author and time (FR-20), and worked time stays correct for reports (FR-22, FR-23).

| Question | Chosen | Alternative | Reason |
|---|---|---|---|
| Approval | + Only the mark status changes | − Recalculate the session | The session is already counted |
| Rejected check-out | + The time stays, the mark is shown as rejected | − Session not counted | Poor GPS at the end must not take away a worked day |
| Rejected check-in, real start known | + The administrator enters `countedFrom`, the time and lateness count from it | − Session not counted | The employee did work, only later |
| Rejected check-in, no start entered | + Session stays in the history, its time is not counted | ~ Session deleted | The history stays complete |
| Rejected check-in of an open session, no start entered | + The session is closed, the employee can check in again | − Left open | Only one session can be open (FR-17) |
| Limits of `countedFrom` | + Between the check-in and the end of the session (or now), same local day | − Any time | A decision cannot add time before the mark or in the future |
| Storage | + Table `mark_review`, one row per mark; the mark keeps its original time and coordinates | ~ Columns in `attendance_record` | Decision data is separate from the measured data |
| Second decision | + 409, a decision is final | ~ Changeable | Simple audit in the MVP |
| Comment | + Required for a rejection, optional for an approval | ~ Always required | The employee loses something only after a rejection |

**Decision:** the "Chosen" column (migration `V3`).
**Trade-offs:** an employee can leave early and check out elsewhere with poor GPS: the time stays even after a rejection, but the
rejected mark is visible in the history. A wrong decision cannot be undone in the MVP. A forgotten check-out has no mark to review;
it is a separate task (WT-23).
