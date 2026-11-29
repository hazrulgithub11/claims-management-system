# 001 — Repo skeleton and Docker Compose PostgreSQL

- **Phase:** 1
- **Labels:** `phase:1`, `area:infra`, `size:S`
- **Depends on:** none
- **Spec / design:** [architecture.md](../architecture.md) §1.3, §2; [README.md](../README.md) (Planned local setup)

## Goal
Create the top-level folder layout, ignore rules and a Docker Compose file that runs PostgreSQL 17 locally.

## Acceptance criteria
- [ ] `backend/` and `frontend/` folders exist (empty placeholders are fine until 002/006).
- [ ] `.gitignore` covers `.env`, `data/`, `backend/target/`, `frontend/node_modules/`, `frontend/dist/`, IDE files.
- [ ] `docker-compose.yml` has one `postgres` service using `postgres:17-alpine`, reads `POSTGRES_DB/USER/PASSWORD/PORT` from `.env`, named volume, healthcheck (`pg_isready`).
- [ ] `cp .env.example .env && docker compose up -d postgres` starts a healthy container; `docker compose ps` shows `healthy`.
- [ ] No secrets committed.

## Notes
- Do not add backend/frontend containers yet (optional later).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
