# Claims Management Platform

Local MVP for an insurance **claims management** take-home: claimants submit and track motor/property claims; officers pick up work from a shared queue and assess it; managers see workload, performance, and liability exposure.

> **No Chubb branding or proprietary assets.** Neutral insurance UI only. **No public hosting.**

## Current status

**Documentation & planning foundation only.** There is intentionally **no** Spring Boot or React application code yet (`pom.xml` / `package.json` arrive in Phase 1). Another AI coding tool (e.g. **Google Antigravity**) should implement from these docs **without** relying on chat history.

| Milestone | State |
| --- | --- |
| Phase 0 — Docs / ADRs / specs / tickets | This PR |
| Phase 1 — Foundation (scaffold, Postgres, Flyway, seed) | Not started |
| Phase 2 — Backend core | Not started |
| Phase 3 — Frontend core | Not started |
| Phase 4 — Integration | Not started |
| Phase 5 — Verification | Not started |

Live tracker: [`progress-tracker.md`](progress-tracker.md)

## Stack (confirmed)

| Layer | Choice |
| --- | --- |
| Backend | Java 21, Spring Boot (proposed pin **4.1.3**), Security + JWT + BCrypt + RBAC, JPA, PostgreSQL, Flyway, Maven, REST |
| Frontend | React 19 + TypeScript + Vite + Tailwind v4 + shadcn/ui + TanStack Query v5 + Axios + React Context auth |
| Shape | Modular monolith + one SPA with three role layouts |
| Out of MVP | Kafka, Angular, staff admin screens, cloud object storage, public deploy |

Details and Mermaid diagrams: [`architecture.md`](architecture.md). Owner decisions: [`docs/implementation-spec.md`](docs/implementation-spec.md). Original brief: [`docs/assessment-brief.txt`](docs/assessment-brief.txt).

## Documentation map

| Path | Purpose |
| --- | --- |
| [`project-overview.md`](project-overview.md) | Purpose, roles, scope, workflows |
| [`architecture.md`](architecture.md) | Stack, modules, ERD, lifecycle, auth flow |
| [`ai-workflow-rules.md`](ai-workflow-rules.md) | AI rules + **Antigravity handoff** |
| [`code-standards.md`](code-standards.md) | Conventions, API envelope, commits |
| [`progress-tracker.md`](progress-tracker.md) | Phases, OPEN questions |
| [`feature-specs/`](feature-specs/) | Per-feature contracts |
| [`architecture-decisions/`](architecture-decisions/) | ADRs |
| [`AI-WORKING-JOURNAL.md`](AI-WORKING-JOURNAL.md) | Brief-required AI direction log |
| [`tickets/`](tickets/) | Issue breakdown (and/or GitHub Issues) |
| [`.env.example`](.env.example) | Planned environment variables |

### Requirement labels

Docs mark **CONFIRMED** (brief/owner), **PROPOSED** (engineering choice), and **OPEN** (do not invent).

## Antigravity handoff

Full rules: [`ai-workflow-rules.md`](ai-workflow-rules.md) § Antigravity handoff.

**Read order:** README → `docs/assessment-brief.txt` → `docs/implementation-spec.md` → `project-overview.md` → `architecture.md` → `ai-workflow-rules.md` → `code-standards.md` → `progress-tracker.md` → relevant `feature-specs/*` → related ADRs → continue `AI-WORKING-JOURNAL.md`.

**Per issue:** open the linked feature spec; implement one independently verifiable slice; update the tracker; commit with `type(scope):` messages; **never invent requirements**.

## Planned local setup (Phase 1+)

> Not runnable as an app until scaffolding lands. Planned steps:

1. Copy `.env.example` → `.env` and adjust placeholders.  
2. Start Postgres: `docker compose up -d` (Compose file to be added in Phase 1).  
3. Backend: Maven run on `SERVER_PORT` (default 8080); Flyway migrates + seeds.  
4. Frontend: Vite dev server; `VITE_API_BASE_URL` points at the API.  
5. Login with **seed accounts** (below).

### Planned env vars

See [`.env.example`](.env.example): `DATABASE_*`, `JWT_*`, `DOCUMENT_*`, `VITE_API_BASE_URL`, Postgres container vars.

### Seed account plan

Staff users are **seeded in a Flyway migration** (no staff management UI — ADR-008).

| Role | Planned email (placeholder) | Password |
| --- | --- | --- |
| Officer | `officer1@example.com` | Defined in seed migration (local placeholder hash) |
| Officer | `officer2@example.com` | Defined in seed migration |
| Manager | `manager@example.com` | Defined in seed migration |
| Claimant (optional demo) | `claimant@example.com` | Defined in seed migration **or** self-register |

**Do not commit real production passwords.** Document the local plaintext only in the seed migration comment / Phase 1 README note for walkthrough convenience.

## Explicit overrides of the brief (already decided)

| Brief preference | MVP decision | ADR |
| --- | --- | --- |
| Angular | React | [005](architecture-decisions/005-react-instead-of-angular.md) |
| REST + Kafka | REST only; events later | [006](architecture-decisions/006-rest-only-no-kafka.md) |

## License / assessment note

Private assessment exercise. Not for public deployment.
