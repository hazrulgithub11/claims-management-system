# Project overview — Claims Management Platform

> **Status legend:** **CONFIRMED** (brief or owner spec) · **PROPOSED** (documented decision) · **OPEN** (do not invent)

## Purpose

Build a local, full-stack **Claims Management Platform** MVP so claimants can report and track motor/property incidents, claims officers can pick up and assess work from a shared queue, and managers can see workload, performance, and liability exposure.

This repository currently contains the **documentation and planning foundation only**. Application code is intentionally deferred for a later AI coding tool (Google Antigravity) to implement from these docs without chat history.

## Authority order

1. Original assessment brief — `docs/assessment-brief.txt` (**CONFIRMED** assessment constraints)
2. Owner implementation decisions — `docs/implementation-spec.md` (**CONFIRMED** stack/roles/rules; explicit overrides of brief tech prefs are recorded in ADRs)
3. Feature specs in `feature-specs/` (contracts for implementation)
4. Architecture decisions in `architecture-decisions/`
5. `code-standards.md` and `ai-workflow-rules.md` (how to build)

Never invent business requirements. If something is **OPEN**, stop and record it in `progress-tracker.md`.

## Business context (**CONFIRMED** from brief)

APAC insurance operations process **motor** and **property** claims across **six markets**. Today:

- Claimants submit by phone/email with little visibility
- Staff work from shared inboxes/spreadsheets
- Managers lack a real-time view of outstanding claims and liability exposure

The platform consolidates submission, processing, and management views into one application.

**Disclaimer (**CONFIRMED**):** No public hosting. No Chubb proprietary information, material, or branding. Use a neutral insurance product name/UI.

## Roles (**CONFIRMED**)

| Role | How created | Core needs |
| --- | --- | --- |
| **Claimant** | Self-registration | Report incident, track claim, upload docs, answer info requests, withdraw when still unassigned |
| **Claims Officer** | Seeded staff account | Shared queue pickup (atomic), assess assigned claims, request info, approve/reject, settle, release with reason |
| **Manager** | Seeded staff account | All-claims visibility, reassign, approve/reject any claim, workload/performance/liability views |

There are **no staff-management screens** in MVP (**CONFIRMED** owner decision).

## Core functionality (in scope for MVP)

| Area | Spec | Status |
| --- | --- | --- |
| Auth & RBAC | `feature-specs/auth-and-authorization.md` | **CONFIRMED** |
| Claim submission | `feature-specs/claim-submission.md` | **CONFIRMED** |
| Atomic assignment / release / reassign | `feature-specs/claim-assignment.md` | **CONFIRMED** |
| Assessment (info request, approve/reject, settle) | `feature-specs/claim-assessment.md` | **CONFIRMED** |
| Withdrawal | `feature-specs/claim-withdrawal.md` | **CONFIRMED** |
| Documents | `feature-specs/document-management.md` | **CONFIRMED** |
| Management dashboard | `feature-specs/management-dashboard.md` | **CONFIRMED** |
| Reporting & liability | `feature-specs/reporting-and-liability-exposure.md` | **CONFIRMED** |
| Audit log | `feature-specs/audit-log.md` | **CONFIRMED** |

## Explicit exclusions / deprioritisations

| Item | Status | Notes |
| --- | --- | --- |
| Angular frontend | **CONFIRMED** override | Brief prefers Angular; owner chose React. See `architecture-decisions/005-react-instead-of-angular.md` |
| Kafka / event bus | **CONFIRMED** override for MVP | Brief asks REST+Kafka (“you decide”); MVP is REST-only. See `architecture-decisions/006-rest-only-no-kafka.md` |
| Staff CRUD / HR screens | **CONFIRMED** out | Seed officers/managers |
| Refresh tokens / SSO | **PROPOSED** out of MVP | Short-lived JWT access token only |
| Cloud object storage | **CONFIRMED** out for MVP | Local disk document storage |
| Public hosting / production deploy | **CONFIRMED** forbidden by brief |
| Multi-tenant org hierarchy, payments, fraud ML | **PROPOSED** out | Beyond assessment MVP |

## Primary workflows (**CONFIRMED**)

1. **Claimant submits** motor/property claim → status `PENDING_ASSIGNMENT`
2. **Officer picks up** from shared queue (atomic) → `UNDER_REVIEW`
3. Optional **info request** → `INFORMATION_REQUESTED` → claimant responds → `UNDER_REVIEW`
4. **Approve** → `APPROVED` then **settle** → `SETTLED`, or **reject** → `REJECTED`
5. **Release** (officer, own claim, reason) → back to `PENDING_ASSIGNMENT`
6. **Withdraw** (claimant, own claim, only while `PENDING_ASSIGNMENT`, reason) → `WITHDRAWN`
7. **Manager** may reassign and approve/reject any claim; decision maker is always the actual actor

Full state machine: `architecture.md` (lifecycle diagram). Transition rules: feature specs + backend must reject invalid transitions.

## Constraints

| Constraint | Status |
| --- | --- |
| Assessment target 2–3h, hard cap 5h | **CONFIRMED** |
| Prefer backend first; partial frontend OK if explained | **CONFIRMED** |
| Meaningful git commit history | **CONFIRMED** |
| AI working journal committed with the work | **CONFIRMED** |
| Server-side enforcement of ownership & transitions | **CONFIRMED** |
| Run locally via Docker Compose Postgres + env vars | **PROPOSED** setup (see README) |

## Stack summary

Canonical detail: `architecture.md` and `docs/implementation-spec.md`.

- **Backend:** Java 21 + Spring Boot (pin noted in architecture) + PostgreSQL + Flyway + JWT/BCrypt/RBAC + Maven modular monolith  
- **Frontend:** React + TypeScript + Vite + Tailwind v4 + shadcn/ui + TanStack Query v5  
- **Communication:** REST only for MVP  

## Documentation map

| File / folder | Topic (single source) |
| --- | --- |
| `docs/assessment-brief.txt` | Original brief |
| `docs/implementation-spec.md` | Owner-confirmed decisions |
| `project-overview.md` | Purpose, scope, roles, workflows |
| `architecture.md` | Stack, modules, ERD, flows, diagrams |
| `ai-workflow-rules.md` | How AI tools must work + Antigravity handoff |
| `code-standards.md` | Coding conventions |
| `progress-tracker.md` | Phase status & open questions |
| `feature-specs/` | Per-feature contracts |
| `architecture-decisions/` | ADRs |
| `AI-WORKING-JOURNAL.md` | AI direction log (brief deliverable) |
| `tickets/` or GitHub Issues | Implementation work units |

## Next milestone

**Phase 1 — Foundation** (scaffolding, Postgres, env, Flyway migrations, seed accounts). See `progress-tracker.md`.
