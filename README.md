# Claims Management Platform (take-home assessment)

A full-stack platform for motor and property insurance claims with three roles — **Claimant**, **Claims Officer**, **Manager** — covering claim submission, a shared atomic pickup queue, assessment, information requests, approval/rejection (with manager override), settlement, withdrawal, local document management, same-transaction audit trail & role-masked timeline, team workload/performance, and per-currency liability exposure.

> **Current state: implemented and verified locally** (all 36 tickets across Phases 1–5 complete; 352 backend tests passing including all 12 mandatory tests; frontend build & lint green).
>
> Neutral demo product. Not affiliated with any insurer; no insurer branding or proprietary material. Local use only — no public hosting.

## Stack
- **Backend (`backend/`):** Java 21 · Spring Boot 4.1.3 · Spring Security 7.1 (HS256 JWT resource server, BCrypt, RBAC) · Spring Data JPA / Hibernate 7.4 · Jackson 3 · PostgreSQL 17 · Flyway 12 · Maven Wrapper (`./mvnw`) · dev-only OpenAPI (`springdoc-openapi-starter-webmvc-ui` 3.2.1) — structured as a modular monolith.
- **Frontend (`frontend/`):** React 19 · TypeScript (`strict: true`) · Vite 8 · Tailwind CSS 4 · shadcn/ui · React Router 8 (data mode) · Axios · TanStack Query 5 (30s polling + focus refetch) · React Context for auth (no Redux).
- **Communication:** REST/HTTP only (no Kafka — see [ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md)).

Versions and official sources: [architecture.md §1](architecture.md#1-technology-stack-and-versions).

## Document map

| File / folder | What it is the single source for |
|---|---|
| [project-overview.md](project-overview.md) | Purpose, original requirements, roles, scope, workflows, constraints, owner overrides |
| [architecture.md](architecture.md) | Versions, modules, DB design, auth, lifecycle table, API index, diagrams |
| [code-standards.md](code-standards.md) | Coding conventions, error codes, DB conventions, the 12 mandatory tests, Definition of Done |
| [ai-workflow-rules.md](ai-workflow-rules.md) | How AI agents and the owner work: plan-before-code, skills, ambiguity, validation, tickets |
| [progress-tracker.md](progress-tracker.md) | Status, phases, ticket checklist, known bugs, testing status, **open questions** |
| [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md) | Required by the brief: log of what was asked of AI, accepted, challenged, overridden |
| [docs/demo-script.md](docs/demo-script.md) | Step-by-step local walkthrough covering all 3 roles, concurrency, reports & Q&A |
| [architecture-decisions/](architecture-decisions/) | ADR-0001 … ADR-0012 |
| [feature-specs/](feature-specs/) | One spec per feature: stories, Given/When/Then, endpoints, DTOs, rules, tests |
| [tickets/](tickets/) | 36 ordered implementation tickets + `issues.json` for GitHub |
| [.env.example](.env.example) | All environment variables (placeholders only) |

## Local setup and run

**Prerequisites:** Docker (with Compose), Java 21 (Eclipse Temurin), Node.js 24 LTS. Maven is included via `./mvnw`.

```bash
# 1. Configure local environment (never commit .env)
cp .env.example .env
# Edit .env to set POSTGRES_PASSWORD / SPRING_DATASOURCE_PASSWORD, APP_JWT_SECRET (>= 32 bytes),
# and SEED_*_PASSWORD values. If a host PostgreSQL already binds port 5432, set POSTGRES_PORT=5433
# and update SPRING_DATASOURCE_URL to localhost:5433.

# 2. Start PostgreSQL 17
docker compose up -d postgres --wait
docker compose ps             # should show (healthy)

# 3. Start Backend (http://localhost:8080)
cd backend
set -a; source ../.env; set +a
./mvnw spring-boot:run        # Flyway runs V1__init_schema.sql; dev profile seeds staff accounts

# 4. Start Frontend (http://localhost:5173, proxies /api to :8080)
cd ../frontend
npm install
npm run dev
```

- **Health check:** `GET http://localhost:8080/actuator/health` → `{"status":"UP"}`
- **Dev OpenAPI / Swagger UI (`dev` profile only):** `http://localhost:8080/swagger-ui.html` (raw spec at `/v3/api-docs`; disabled outside `dev`)
- **Walkthrough guide:** [docs/demo-script.md](docs/demo-script.md)
- **Reset local database:** `docker compose down -v` (deletes local PostgreSQL volume)

### Verification & tests
```bash
# Backend unit, slice & Testcontainers PostgreSQL 17 integration tests (Docker required)
cd backend && ./mvnw verify

# Frontend TypeScript check, production build & lint
cd frontend && npm run build && npm run lint
```

### Environment variables
All variables are documented with placeholders in [.env.example](.env.example): PostgreSQL connection, `APP_JWT_SECRET` (≥ 32 UTF-8 bytes; backend fails fast if shorter) and `APP_JWT_TTL_MINUTES`, `APP_CORS_ALLOWED_ORIGINS`, `APP_STORAGE_DIR` for local uploads, `APP_MARKETS` (`CODE:ISO3` pairs — see OQ-05/OQ-06), and dev seed account settings.

### Seed accounts (no real passwords in git)
With `SPRING_PROFILES_ACTIVE=dev`, idempotent startup seeders (`StaffSeeder` + `DemoDataSeeder`, [ADR-0009](architecture-decisions/ADR-0009-seeded-staff-accounts.md)) create accounts from env vars:

| Account | Env vars | Role |
|---|---|---|
| Manager | `SEED_MANAGER_EMAIL`, `SEED_MANAGER_PASSWORD` | MANAGER |
| Officer 1 | `SEED_OFFICER1_EMAIL`, `SEED_OFFICER1_PASSWORD` | OFFICER |
| Officer 2 | `SEED_OFFICER2_EMAIL`, `SEED_OFFICER2_PASSWORD` | OFFICER |
| Demo claimant & 6 sample claims (optional, `APP_SEED_DEMO_DATA=true`) | `SEED_DEMO_CLAIMANT_EMAIL`, `SEED_DEMO_CLAIMANT_PASSWORD` | CLAIMANT |

Claimants can also self-register via `/register`. Staff accounts cannot be created through the UI or API.

## Assessment deliverables checklist (from the brief)
- [x] Git repository with meaningful commit history (incremental Conventional Commits per ticket)
- [x] Working application that can be started locally (verified end-to-end with PostgreSQL 17, Spring Boot 4.1.3 & Vite 8)
- [x] AI working journal committed alongside the code — [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md)
- [x] Supporting documentation — core docs, 12 ADRs, 9 feature specs, 36 tickets & [docs/demo-script.md](docs/demo-script.md)
