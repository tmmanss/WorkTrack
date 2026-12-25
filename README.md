# WorkTrack

Information system for employee attendance and working time tracking based on geolocation.
Capstone Project 2026, 6B06102 Software Engineering, Astana IT University. Individual project.

## Description

WorkTrack is a client-server system: a Flutter mobile app for employees, a React web panel for administrators,
a Spring Boot REST backend and a PostgreSQL database. Employees check in and check out in the app; the server
checks the device location against the workplace geofence and calculates working time, lateness and overtime.

## Problem

Mobile attendance apps with geofencing usually check only the moment of check-in and check-out.
GPS position is uncertain (accuracy, indoor drift), so honest employees can be rejected, and the time between
the two marks is not checked at all: an employee can check in, leave for a few hours and check out on return.
Continuous tracking would close this gap, but employees do not accept it.

WorkTrack handles this with server-side geofence validation, a "needs review" status for marks with poor
GPS accuracy instead of automatic rejection, and (as an evaluated extension) short randomised presence checks
during the shift.

## Target users

- **Employee**: Android app for check-in/out, schedule, history, requests and presence checks.
- **Administrator / employer**: web panel for employees, workplaces, schedules, attendance review and reports.

Target context: small and medium organisations with fixed workplaces (restaurants, clubs, offices).
Five interviews with employers and employees are in [docs/02-relevance-evidence.md](docs/02-relevance-evidence.md).

## Expected outcomes

- Working prototype: Android app, web panel, backend and PostgreSQL database.
- Requirements, architecture and diagrams, verification plan with test results.
- Evaluation of presence checks against a check-in/check-out-only baseline.

## Team

| Role | Name |
|---|---|
| Student | Mansur Tasbolat |
| Supervisor | Konstantin Latuta |

## Scope and status

- **MVP:** authentication and roles, workplaces with geofence, schedules, check-in/out with server-side
  validation, review of uncertain marks, working time calculation, attendance list, day/week/month reports.
- **Should, after the MVP:** presence checks between check-in and check-out, absence requests, session correction by the
  administrator, CSV export.
- **Out of scope for now:** face recognition and photo at check-in, remote work mode, task module,
  payroll and fines, continuous tracking, iOS testing.
- **Status (25.12.2026):** the core scenario works: login in the Android app, check-in with geolocation, server validation,
  review of uncertain marks, check-out, worked time. 20 of 24 MVP functions are done. Next: attendance and statistics API, web panel.
  Boundary of the MVP: [docs/06-requirements.md](docs/06-requirements.md), section 8. Supervisor comments:
  [docs/11-supervisor-feedback.md](docs/11-supervisor-feedback.md).

## Technologies

Backend: Java, Spring Boot, Spring Security, Spring Data JPA. Database: PostgreSQL.
Mobile: Flutter (Dart), tested on Android. Web: React, TypeScript. API: REST (OpenAPI), push via FCM.
Why these were chosen: [docs/05-technology-comparison.md](docs/05-technology-comparison.md).

## Repository structure

| Path | Content |
|---|---|
| `docs/` | Proposal, evidence, literature review, comparisons, requirements, architecture, plans |
| `docs/evaluation/` | Interview guide and anonymised interview answers |
| `docs/prototype/` | Clickable HTML prototype (`mobile.html`, `web.html`) and screenshots |
| `diagrams/` | PlantUML sources and exported diagrams |
| `tests/` | Test data, experiments, load and e2e tests (empty for now) |
| `config/` | Configuration example with placeholder values (`.env.example`) |
| `src/backend/` | Spring Boot backend (Maven, Java 21) |
| `src/mobile/` | Flutter employee app (Android) |
| `src/web-admin/` | React administrator panel (will be added with the code) |
| `docker-compose.yml` | Local PostgreSQL (optional, see below) |
| `.github/workflows/` | CI: backend and mobile tests on every pull request |

No passwords, API keys or personal data are stored in the repository. Use `config/.env.example`.

## Links

- YouTrack: [https://work-truck.youtrack.cloud/projects/WT/agiles/204-1/current](https://work-truck.youtrack.cloud/projects/WT/agiles/204-1/current)
- Documentation: [docs/](docs/)
- Prototype: [docs/08-prototype.md](docs/08-prototype.md)
- Project plan and risks: [docs/10-project-plan.md](docs/10-project-plan.md)
- Reports for submission: [docs/reports/](docs/reports/)
- AI use log: [docs/ai-log.md](docs/ai-log.md)

## Setup, run and test

### Requirements

- JDK 21 (`JAVA_HOME` must point to it); Maven is not needed, the wrapper `mvnw` downloads it.
- PostgreSQL 17: either installed locally, or started with Docker (`docker compose`).
- Flutter (stable channel, tested with 3.41.5) and Android SDK; an Android device or emulator.
- Docker is optional locally. Backend integration tests use Testcontainers and are **skipped without Docker**;
  they always run in CI.

### 1. Configuration

Copy `config/.env.example` to `.env` in the repository root and set real values: at least `DB_PASSWORD` and
`JWT_SECRET` (random, at least 32 bytes, for example from `openssl rand -base64 48`; the backend does not start without it).
`.env` is ignored by git. The backend reads it automatically; real environment variables take precedence.

### 2. Database

Option A, local PostgreSQL. Create the user and database once (as the `postgres` superuser), using the
values from `.env`:

```sql
CREATE USER worktrack_user WITH PASSWORD 'your_password';
CREATE DATABASE worktrack OWNER worktrack_user;
```

Option B, Docker: `docker compose up -d`. If a local PostgreSQL already uses port 5432, set `DB_PORT=5433`
and `DB_URL=jdbc:postgresql://localhost:5433/worktrack` in `.env`.

The schema is created by Flyway migrations when the backend starts.

Demo data (local development only) is added when `FLYWAY_LOCATIONS` in `.env` includes `classpath:db/demo`:
one organization, workplace and schedule, and the users `admin@demo.example` and `employee@demo.example`.
Both get the password from `DEMO_PASSWORD`. Changing it later does not change existing demo users.
A database with demo data does not start without `db/demo` (Flyway validation); to work without it, use a new database.

### 3. Backend

```bash
cd src/backend
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
```

Check: `http://localhost:8080/actuator/health` returns `{"status":"UP"}`.

API documentation: with `OPENAPI_ENABLED=true` in `.env`, open `http://localhost:8080/swagger-ui.html`. Call
`POST /api/auth/login`, copy `accessToken` and paste it into the "Authorize" dialog. The API has no registration yet, so
the first administrator comes from the demo data (section 2).

### 4. Mobile app

```bash
cd src/mobile
flutter pub get
flutter run                 # Android emulator, backend on this computer (port 8080)
```

A phone connected by USB needs a forwarded port and another address:

```bash
adb reverse tcp:8080 tcp:8080
flutter run --dart-define=API_BASE_URL=http://localhost:8080
```

Log in with an employee account, for example the demo employee (section 2). Plain HTTP works only in debug builds;
a release build needs an HTTPS address.

Check-in works only inside the work zone of an assigned workplace. The demo office is an arbitrary point in Astana, so set the
emulator position before pressing the button (longitude first), or change the workplace coordinates in the admin API:

```bash
adb emu geo fix 71.4180 51.0900
```

### 5. Tests

```bash
cd src/backend && ./mvnw test
cd src/mobile && flutter analyze && flutter test
```

CI (`.github/workflows/ci.yml`) runs the same checks on every pull request and on `main`.

## Workflow

- Each work item is a YouTrack task `WT-N`. Branch `WT-N-short-name`, commit `WT-N: description`,
  pull request into `main` (example: branch `WT-3-literature-review`, commit `WT-3: Add literature review`).
  The first commits used the old prefix `DIP`.
- `main` is the reviewed baseline. The supervisor reviews selected pull requests.
- Every submitted stage gets a git tag (`prob-period-1`, `pa1`, then the next pre-defenses). Tags are not moved.
