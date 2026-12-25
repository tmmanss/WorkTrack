# Backend (Java, Spring Boot)

Decisions: ADR-2, ADR-3, ADR-4, ADR-6 to ADR-9, ADR-12 to ADR-16, ADR-19 in `docs/05`. Components: `docs/07`, `diagrams/03-components.puml`.

## Stack (fixed)
Maven + `mvnw`, Java 21 LTS, Spring Boot (version pinned in `pom.xml`), Spring Security, Spring Data JPA,
PostgreSQL, Flyway (SQL in `src/main/resources/db/migration`), springdoc-openapi, JUnit 5, Mockito, Testcontainers.

## Architecture
- One deployable application. Packages by feature (`auth`, `organization`, `workplace`, `schedule`,
  `attendance`, `timecalc`, `report`), each with controller -> service -> repository -> entity inside.
- Controllers: REST, DTOs, Bean Validation only. Services: business logic and `@Transactional`.
  Controllers never call repositories; entities never leave the service layer.
- The server decides: distance on the WGS84 ellipsoid (ADR-15, no PostGIS in MVP), status ACCEPTED / REJECTED / NEEDS_REVIEW,
  server time (`timestamptz`), duplicates via client request ID (FR-14 to FR-17).
- A mark and its work session are saved in one transaction (NFR-08).
- A review decision is final and is the only change of a saved mark; only `counted` sessions count (ADR-19).
- Auth (ADR-9): access JWT 15 min in `Authorization: Bearer`; refresh token 14 days, stored hashed,
  rotated on use, refused for deactivated users. Lifetimes come from configuration. BCrypt for passwords.
- Admin endpoints live under `/api/admin/**`; all other endpoints need a token unless listed in `SecurityConfig`.
- The organization and user ID come from the token (`CurrentUser`), never from request data; foreign IDs give 404.
- One error format (RFC 9457 problem details) via `@ControllerAdvice` in `common`; 400 for invalid input (NFR-03), 401/403 for auth.
- Thresholds (accuracy, grace period) come from organization settings (FR-25).

## Clean code
- Domain logic (distance, status decision, time calculation) in plain classes without Spring.
- Configuration through environment variables; only `config/.env.example` is committed.

## Testing
- Unit: geofence at least 5 coordinate cases (FR-14), distance error below 1 m (NFR-09),
  time calculation at least 5 sessions (FR-22), duplicates (FR-17).
- Integration (Testcontainers PostgreSQL): 401 without token, 403 for Employee on every admin endpoint.
- Coverage at least 70% for geofence and calculation modules (NFR-12).

## Do not
- Use `ddl-auto` other than `validate`, or edit an applied Flyway migration (add a new one).
- Put business logic in controllers or trust client time.
- Store continuous location tracks (NFR-05).
- Add PostGIS, WebSocket or extra services without a new ADR.
