# AI working journal

**Required deliverable from the assessment brief:** a running log of what was asked of the AI, what was accepted, what was challenged, and what was overridden, with brief reasoning. Does not need to be polished.

## How to use (template)

Copy this block for each entry:

```
### YYYY-MM-DD — <short title>
- **Asked:** …
- **AI suggested:** …
- **Accepted:** …
- **Challenged:** …
- **Overridden:** …
- **Reasoning:** …
```

Rules:

- Be factual. Do not invent sessions that did not happen.
- Prefer linking to ADRs / specs when a decision was written down.
- Continue this file during implementation (Antigravity / other tools).

---

## Entries

### 2026-11-29 — Documentation-first foundation (no application code)

- **Asked:** Produce only the planning/documentation foundation for a Full-stack YGP claims platform so another AI tool (Google Antigravity) can build later without chat history. Explicitly **do not** create Spring Boot/React application code, `pom.xml`, or `package.json`.
- **AI suggested:** Full docs set: root planning files, feature specs, ADRs, journal, README handoff, `.env.example`, and GitHub issues/tickets; verify library versions against public registries.
- **Accepted:**
  - Docs-only scope for this phase
  - Owner stack from `docs/implementation-spec.md` (Spring Boot, React, PostgreSQL, JWT, modular monolith, etc.)
  - Mandatory feature-spec and ADR set
  - Progress tracker initialised with phases 1–5 and nothing built yet
- **Challenged:**
  - Brief prefers **Angular** and **REST + Kafka**
  - Whether Spring Boot “3.x LTS” exists as a label
- **Overridden:**
  - **Angular → React** per owner confirmation (see `architecture-decisions/005-react-instead-of-angular.md`)
  - **Kafka scoped out of MVP** per owner; REST-only with future event candidates documented (`architecture-decisions/006-rest-only-no-kafka.md`)
  - Application scaffolding deferred until Phase 1 issues (docs-first)
- **Reasoning:** Assessment grades decisions and AI direction. Writing specs/ADRs before code makes overrides explicit, keeps requirements non-hallucinated, and gives Antigravity a single source of truth. Version check showed Spring Boot has no official LTS label; proposed pin **4.1.3** on Java 21 rather than an OSS-ended 3.5 line.

### 2026-11-29 — Atomic assignment strategy chosen on paper

- **Asked:** ADR must pick atomic assignment approach (conditional update vs optimistic/pessimistic locking) with justification.
- **AI suggested:** Conditional `UPDATE … WHERE status = PENDING_ASSIGNMENT` requiring `rowsUpdated == 1`, same transaction as assignment insert + audit; optional partial unique index on active assignments.
- **Accepted:** Conditional update as MVP locking strategy (`architecture-decisions/004-atomic-assignment-locking.md`).
- **Challenged:** Pure version-column optimistic locking and `SELECT FOR UPDATE` pessimistic locking as defaults.
- **Overridden:** Not using pessimistic locking as the primary story (still valid fallback if needed later).
- **Reasoning:** Clearest “one winner” semantics for the mandatory two-officer test and easy to explain under time pressure.

### 2026-11-29 — Migration tool verification

- **Asked:** Verify/choose migration tool (Flyway vs alternatives) for Spring Boot + PostgreSQL.
- **AI suggested:** Flyway SQL migrations over Liquibase for MVP simplicity; forbid Hibernate ddl-auto for schema ownership.
- **Accepted:** Flyway (`architecture-decisions/002-spring-boot-postgres-flyway.md`).
- **Challenged:** Liquibase flexibility vs assessment clarity.
- **Overridden:** Liquibase not selected for MVP.
- **Reasoning:** Versioned SQL is reviewable in git and integrates cleanly with Spring Boot; enough for seed + constraints.

### 2026-11-29 — GitHub issues + tickets fallback

- **Asked:** Create small independently verifiable GitHub issues in `hazrulgithub11/claims-management-system` with phase/area labels; if impossible, write `tickets/` markdown.
- **AI suggested:** Custom labels `phase-*` / `area-*` plus enhancement issues ordered by phase; mirror as `tickets/NNN-*.md`.
- **Accepted:** Issues #3–#20 (and #14 scaffold) with phase/area in titles; `tickets/` index linking them; label `enhancement` applied where allowed.
- **Challenged:** Reliance on custom labels alone for filtering.
- **Overridden:** Could not create/edit/close labels or mutate issues after create (HTTP 403 on label/update/close APIs). Issues #1–#2 remain as accidental probes (create-only permission).
- **Reasoning:** Create-issue worked; document limitation honestly; tickets folder remains source of ordered work even if GitHub UI is noisy.
