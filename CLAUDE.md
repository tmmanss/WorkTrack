# WorkTrack

Individual capstone project (Astana IT University, 2026): information system for employee attendance
and working-time tracking based on geolocation. Monorepo: Spring Boot backend, React + TypeScript web
admin, Flutter mobile app (Android), PostgreSQL.
Stage: core scenario works (backend, Android app); web panel not started. PA2 and MTR reports in `docs/reports/`.
Repository files are written in English; chat with the student in Russian.

## Priority: MVP first
- MVP = Must requirements in `docs/06-requirements.md`: auth and roles, workplaces with geofence,
  schedules, check-in/out with server-side validation, NEEDS_REVIEW review, time calculation, reports.
- Committee feedback: scope is too large (44 FR). The MVP boundary and cut list are approved
  (`docs/06` section 8). Until all Must functions are done, do not plan or implement Should/Could features (presence checks, requests, CSV export, FR-38 to FR-44).
- Critical logic (geofence, GPS accuracy status, time calculation, access control) lives only on the server.

## Where things are
Read only what the current task needs; link to files instead of copying their content.

| Path | Content |
|---|---|
| `README.md` | Overview, status, workflow summary |
| `docs/01-proposal.md` | Aim, objectives, scope |
| `docs/02`-`docs/04` | Relevance evidence, literature review, systems comparison |
| `docs/05-technology-comparison.md` | All ADRs (ADR-1 to ADR-5 stack, ADR-6+ implementation) |
| `docs/06-requirements.md` | FR/NFR with MoSCoW priority and acceptance criteria |
| `docs/07-architecture.md` | Principles, components, UC-FR-component mapping |
| `docs/08-prototype.md`, `docs/prototype/` | Clickable HTML prototype and screenshots |
| `docs/09-verification-plan.md` | Tests and metrics |
| `docs/10-project-plan.md` | Plan, milestones, risks (R1...) |
| `docs/11-supervisor-feedback.md` | Supervisor comments, open questions |
| `docs/12-standards-check.md` | ISO 29148, ISO 42010, laws of Kazakhstan |
| `docs/ai-log.md`, `docs/reports/` | AI use log; submitted reports (Word) |
| `docs/evaluation/` | Interview guide, anonymised answers (I1 to I5) |
| `diagrams/*.puml`, `diagrams/exports/` | PlantUML sources, PNG/SVG exports |
| `src/backend/`, `src/web-admin/`, `src/mobile/` | Code; each part has its own CLAUDE.md |
| `tests/` | Test data, experiments, load and e2e tests |
| `config/.env.example` | Configuration placeholders |
| `.claude/rules/` | `git-workflow.md`, `docs-quality.md` |

## Current focus: Pre-Defense 2
Known limitations named by the Pre-Defense 1 committee, to be closed:
1. Explicit MVP cut list (in/out per FR) and reduced scope.
2. Database schema (Flyway migrations), final ER diagram, sequence diagrams (check-in/out, NEEDS_REVIEW review).
3. Technical spike: Android background location limits.
4. GPS accuracy check on physical devices.
5. Threat model (authentication, location data, spoofing); it also reviews ADR-9.
6. Literature review: verify sources, systems-comparison cells, secondary legal references.
7. Work through YouTrack tasks with PR checkpoints every two weeks.

## Workflow
Details: `.claude/rules/git-workflow.md`.
- Tasks live in YouTrack, project `WT`. Branch `WT-N-short-name`, commits `WT-N: ...`,
  PR into `main` with the task ID, a description and how it was verified.
- One task = one session. Stay inside the task scope; record other findings as proposed new tasks.
- Before writing code or editing documents, show a plan and wait for confirmation.
- A task is done only when all its acceptance criteria are met.
- Move a task to Done only after the student confirms and the PR is merged.
- Diagrams and docs are updated in the same PR as the change they describe.
- Submitted git tags (`prob-period-1`, `pa1`, later stages) are never moved, deleted or re-created.
- No secrets in the repository; only `config/.env.example` with placeholders (NFR-04).

## Technical decisions
- Decisions in `docs/05` (ADR-1 to ADR-19) are binding. Follow them; do not re-decide them in a new session.
- Routine technical choices not covered there (a library, a tool, a version, a config value): choose
  yourself, then record the choice as a new ADR in `docs/05` in the same change, so later sessions reuse it.
- Product, scope, privacy and security-policy decisions: ask the student and propose an ADR task.
- Changing an accepted ADR needs the student's OK and a new ADR that supersedes it.

## Documentation quality
Details: `.claude/rules/docs-quality.md`.
- Never invent sources, quotes or characteristics of third-party systems.
- Mark everything not checked as `[UNVERIFIED]`; a verified claim gets a link and an access date.

## YouTrack task creation
When the student gives only a task title:
1. Draft: description, expected result, checkable acceptance criteria, priority, due date.
   If the due date is unknown, ask.
2. Show the draft and wait for "OK".
3. Only then create the task in YouTrack via MCP; return the task ID and branch name `WT-N-short-name`.
If the YouTrack MCP server is not connected, say so and hand over the draft for manual creation.
