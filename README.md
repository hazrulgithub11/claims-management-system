# Claims Management Platform (take-home assessment)

A platform for motor and property insurance claims with three roles — **Claimant**, **Claims Officer**, **Manager** — covering submission, a shared pickup queue, assessment, information requests, approval/rejection, settlement, withdrawal, audit trail, team workload/performance and liability exposure.

> **Current state: documentation and planning only.** No application code has been written yet. The documents below are the source of truth for the AI coding agent (or developer) that will build it, and are written so that no chat history is needed.
>
> Neutral demo product. Not affiliated with any insurer; no insurer branding or proprietary material. Local use only — no public hosting.

## Stack (planned)
- **Backend:** Java 21 · Spring Boot 4.1 · Spring Security 7 (JWT resource server, BCrypt, RBAC) · Spring Data JPA / Hibernate 7 · PostgreSQL 17 · Flyway · Maven — a modular monolith.
- **Frontend:** React 19 · TypeScript · Vite 8 · Tailwind CSS 4 · shadcn/ui · React Router 8 · Axios · TanStack Query 5 · React Context for auth.
- **Communication:** REST/HTTP only (no Kafka — see ADR-0007).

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
| [architecture-decisions/](architecture-decisions/) | ADR-0001 … ADR-0012 |
| [feature-specs/](feature-specs/) | One spec per feature: stories, Given/When/Then, endpoints, DTOs, rules, tests |
| [tickets/](tickets/) | 36 ordered implementation tickets + `issues.json` for GitHub |
| [.env.example](.env.example) | All environment variables (placeholders only) |

## Read order for the implementing agent
1. This README
2. [project-overview.md](project-overview.md)
3. [architecture.md](architecture.md)
4. [code-standards.md](code-standards.md)
5. [ai-workflow-rules.md](ai-workflow-rules.md)
6. [progress-tracker.md](progress-tracker.md) → find the current milestone and next ticket
7. The ticket in [tickets/](tickets/) and the feature spec it links to (plus linked ADRs)

Then follow the per-ticket workflow in [ai-workflow-rules.md §4](ai-workflow-rules.md#4-standard-workflow-for-each-ticket).

## Planned local setup (to be made true by tickets 001–006)

**Prerequisites:** Docker (with Compose), Java 21 (Temurin), Node.js 24 LTS. Maven comes via the wrapper.

```bash
# 1. Configure
cp .env.example .env          # then set POSTGRES_PASSWORD, APP_JWT_SECRET, seed passwords

# 2. Database
docker compose up -d postgres # postgres:17-alpine on localhost:5432, data in a named volume

# 3. Backend (http://localhost:8080)
cd backend
set -a; source ../.env; set +a
./mvnw spring-boot:run        # Flyway migrates the schema; dev profile seeds staff accounts

# 4. Frontend (http://localhost:5173, proxies /api to :8080)
cd ../frontend
npm install
npm run dev
```

Tests: `cd backend && ./mvnw verify` (needs Docker for Testcontainers) · `cd frontend && npm run build && npm run lint`.

Reset the database: `docker compose down -v` (deletes local data).

### Environment variables
All listed with placeholders in [.env.example](.env.example): database connection, `APP_JWT_SECRET` (≥ 32 bytes) and `APP_JWT_TTL_MINUTES`, `APP_CORS_ALLOWED_ORIGINS`, `APP_STORAGE_DIR` for uploads, `APP_MARKETS` (market:currency pairs — see open question OQ-05), and seed account settings.

### Seed accounts (plan — no real passwords in git)
With `SPRING_PROFILES_ACTIVE=dev`, an idempotent startup seeder creates staff accounts from env vars ([ADR-0009](architecture-decisions/ADR-0009-seeded-staff-accounts.md)):

| Account | Env vars | Role |
|---|---|---|
| Manager | `SEED_MANAGER_EMAIL`, `SEED_MANAGER_PASSWORD` | MANAGER |
| Officer 1 | `SEED_OFFICER1_EMAIL`, `SEED_OFFICER1_PASSWORD` | OFFICER |
| Officer 2 | `SEED_OFFICER2_EMAIL`, `SEED_OFFICER2_PASSWORD` | OFFICER |
| Demo claimant (optional, `APP_SEED_DEMO_DATA=true`) | `SEED_DEMO_CLAIMANT_EMAIL`, `SEED_DEMO_CLAIMANT_PASSWORD` | CLAIMANT |

Claimants can also self-register in the app. Staff cannot be created through the UI or API.

## Assessment deliverables checklist (from the brief)
- [ ] Git repository with meaningful commit history
- [ ] Working application that can be started locally
- [x] AI working journal committed alongside the code — started: [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md)
- [x] Supporting documentation — this folder
