# Progress tracker

Last updated: 2026-11-29 (documentation foundation phase)

> Keep this file current after every verifiable slice. Antigravity must update it when implementing.

## Current milestone

**Phase 1 — Foundation** (not started in code)

Goal when implementation begins: inspect docs, scaffold backend/frontend projects, Docker Compose Postgres, `.env`, Flyway baseline + seed users, empty secured app boots locally.

## Phase status

| Phase | Name | Status | Notes |
| --- | --- | --- | --- |
| 0 | Documentation & planning | **In progress → complete on merge of docs PR** | This PR: overview, architecture, specs, ADRs, journal, tickets/issues |
| 1 | Foundation | **Not started** | No `pom.xml` / `package.json` yet by design |
| 2 | Backend core | **Not started** | Auth, claims, assignment, assessment, docs, audit APIs |
| 3 | Frontend core | **Not started** | Three role layouts + critical screens |
| 4 | Integration | **Not started** | End-to-end flows against local API |
| 5 | Verification | **Not started** | Mandatory 12 tests + manual walkthrough notes |

## Done

- [x] Capture assessment brief and owner implementation spec under `docs/`
- [x] Root planning docs (`project-overview`, `architecture`, `ai-workflow-rules`, `code-standards`, this tracker)
- [x] Feature specs for all major MVP features
- [x] ADRs for stack, locking, React override, Kafka scope-out, disk storage, seeded staff
- [x] AI working journal template + documentation-phase entries
- [x] README Antigravity handoff + `.env.example`
- [x] Work breakdown as GitHub issues (#3–#20 usable; #1–#2 probes) + `tickets/` markdown index
- [x] Note: custom `phase-*` / `area-*` labels could not be created (GitHub token 403 on labels API); phase/area encoded in issue titles and ticket files

## Pending (implementation)

- [ ] Phase 1 scaffold (Spring Boot modular monolith + React Vite app)
- [ ] `docker-compose.yml` for PostgreSQL
- [ ] Flyway migrations + seed staff/claimant accounts
- [ ] Phase 2–5 per feature specs and issues

## Known bugs

None (no application code).

## Testing status

| Suite | Status |
| --- | --- |
| Backend mandatory scenarios (12) | Not written |
| Frontend unit/UI | Not written |
| Manual E2E walkthrough | Not started |

## Outstanding decisions (**OPEN** / still **PROPOSED**)

| ID | Topic | Status | Guidance |
| --- | --- | --- | --- |
| Q1 | Exact six market codes | **OPEN** | Brief unnamed. Architecture proposes `SG,HK,MY,TH,VN,ID` for seed — confirm or replace during Phase 1 |
| Q2 | Spring Boot pin 4.1.3 vs 4.2.0 | **PROPOSED** 4.1.3 | Both support Java 21; record final pin in `pom.xml` when scaffolding |
| Q3 | JWT TTL minutes | **PROPOSED** 15–60 min via `JWT_EXPIRATION_MS` | Pick a default in Phase 1 config |
| Q4 | Max upload size / MIME allowlist | **PROPOSED** | e.g. PDF/JPEG/PNG, 5–10 MB — finalize in document feature implementation |
| Q5 | Claim reference format | **PROPOSED** | e.g. `CLM-YYYYMMDD-XXXX` — define in submission service |
| Q6 | Manager settle / request-info | **CONFIRMED** do not assume | Owner: don't assume manager can request info or settle unless brief requires — **MVP: officers only** for those actions |
| Q7 | Info-request entity shape | **PROPOSED** in ERD | Owner required entity; column-level detail may refine in migration |
| Q8 | Pagination defaults | **PROPOSED** page size 20 | Apply consistently |

## Definition of “phase done”

- **Phase 1:** Compose up, migrations apply, seed users login via API, README start steps work  
- **Phase 2:** Mandatory APIs + 12 tests green  
- **Phase 3:** Role layouts render critical screens against API  
- **Phase 4:** Happy paths for claimant/officer/manager walkthrough  
- **Phase 5:** Tracker shows verification complete; journal updated; known gaps listed honestly
