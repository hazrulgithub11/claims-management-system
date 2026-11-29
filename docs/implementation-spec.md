# Implementation spec (owner-confirmed)

> **Source of truth for stack and MVP decisions.** Where this conflicts with the original assessment brief (`docs/assessment-brief.txt`), the **brief wins on assessment constraints**; owner overrides on tech choices are recorded as explicit overrides in `architecture-decisions/` and `AI-WORKING-JOURNAL.md`.

Status labels used across docs:

| Label | Meaning |
| --- | --- |
| **CONFIRMED** | From the original brief or this owner-confirmed spec |
| **PROPOSED** | Defensible engineering choice not yet locked by code |
| **OPEN** | Unresolved; do not invent an answer in implementation |

## Role / constraints

- Senior full-stack engineer + architect. Build working Claims Management Platform MVP.
- Assessment hard cap 5h; MVP target 2–3h. Don't overengineer.
- No Chubb branding/assets; neutral insurance UI.
- Must run locally (no public hosting).

## Stack (**CONFIRMED**)

| Layer | Choice |
| --- | --- |
| Backend | Java, Spring Boot, Spring Security, JWT (short-lived access token only), BCrypt, RBAC, Spring Data JPA/Hibernate, PostgreSQL, REST, Maven |
| Structure | Modular monolith by domain: auth, users, claims, assignments, documents, decisions, management, audit |
| Frontend | React + TypeScript + Vite + Tailwind + shadcn/ui + React Router + Axios + TanStack Query + React Context for auth. No Redux. ONE app with three role layouts |
| Messaging | No Kafka. Critical claim ops synchronous; optional Spring `@Async` for non-critical notifications only |

### Frontend folder plan (**CONFIRMED**)

```
src/app/{router.tsx,providers.tsx}
src/features/{auth,claims,assignments,documents,management}
src/layouts/{ClaimantLayout,OfficerLayout,ManagerLayout}.tsx
src/components
src/lib/api.ts
```

## Roles (**CONFIRMED**)

| Role | Capabilities |
| --- | --- |
| Claimant | Register, login, submit motor/property claims, upload docs, view **own** claims only, track status, respond to info requests, withdraw (mandatory reason) only when `PENDING_ASSIGNMENT` |
| Claims Officer (seeded) | Shared `PENDING_ASSIGNMENT` queue, atomic pickup, process only own assigned claims, review docs, request info, review responses, approve/reject, record settlement amount, mark settled, release own claim with mandatory reason → `PENDING_ASSIGNMENT` (keep assignment history) |
| Manager (seeded) | View all claims + details, approve/reject **any** claim, reassign between officers, team workload, team performance, liability exposure. Always record actual decision maker. **No staff management screens**; staff via seed. Do **not** assume manager can request info / settle unless brief requires |

## Lifecycle (**CONFIRMED**)

```
PENDING_ASSIGNMENT --(officer pickup)--> UNDER_REVIEW
UNDER_REVIEW --(request info)--> INFORMATION_REQUESTED
INFORMATION_REQUESTED --(customer responds)--> UNDER_REVIEW
UNDER_REVIEW --(approve)--> APPROVED | --(reject)--> REJECTED
APPROVED --(settlement)--> SETTLED
PENDING_ASSIGNMENT --(claimant withdraw, reason)--> WITHDRAWN
UNDER_REVIEW --(officer release, reason)--> PENDING_ASSIGNMENT
```

Backend rejects invalid transitions. Released claim can then be withdrawn by claimant.

## Mandatory backend rules (**CONFIRMED**)

1. Claimant ownership  
2. Officer ownership of assigned claims  
3. Shared queue visible to all officers  
4. Atomic assignment (transactions + locking/conditional update; two officers never both succeed)  
5. Manager override  
6. Release only own  
7. Withdrawal only owner & pending  
8. Audit actor/timestamp/reasons  

Enforce everything server-side.

## Data model (**CONFIRMED** suggested shape)

- `User(id, name, email, password_hash, role, active, created_at)`
- `Claim(id, claim_reference, claimant_id, claim_type, market, status, incident_date, incident_description, estimated_loss, settlement_amount, created_at, updated_at)`
- `ClaimAssignment(id, claim_id, officer_id, assigned_by, assigned_at, released_at, release_reason, assignment_status)` — keeps history
- `ClaimDocument(id, claim_id, uploaded_by, file_name, file_type, storage_path, uploaded_at)`
- `ClaimDecision(id, claim_id, decision, decision_reason, settlement_amount, decided_by, decided_at)`
- `AuditLog(id, entity_type, entity_id, action, actor_id, details, created_at)`
- **Plus** info request/response entity (owner: add this)

FKs, indexes, constraints, timestamps. Migrations + seed data.

## API surface (**CONFIRMED** — adjust to REST conventions)

- `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`
- `POST /api/claims`, `GET /api/claims`, `GET /api/claims/{id}`, `POST /api/claims/{id}/withdraw`
- `GET /api/assignments/queue`, `POST /api/claims/{id}/assign|release|reassign`
- `POST /api/claims/{id}/request-information|respond-information|approve|reject|settle`
- `POST/GET /api/claims/{id}/documents`
- `GET /api/management/dashboard|workload|performance|liability-exposure`

DTOs only, consistent response shape, proper status codes, validation, centralized exception handling, pagination where appropriate.

## Frontend screens (**CONFIRMED**)

Professional responsive UI with shadcn/ui.

- **Claimant:** overview, status summary, recent claims, submit claim, detail+timeline, uploads, info responses, withdraw when eligible
- **Officer:** assigned overview, shared queue, details+docs, assessment, request info, approve/reject, settlement, release with reason
- **Manager:** summary, awaiting assignment, under review, approved/rejected, workload, performance, liability exposure, search/filter, reassign, approve/reject any
- Loading/empty/error states, form validation, confirm dialogs, toasts, status badges

## Reporting (**CONFIRMED**)

- Workload: claims per officer, under review count, pending count
- Performance: processed, approvals/rejections, processing time where data supports
- Liability: total estimated exposure, total approved settlement, outstanding exposure
- DB-derived only; distinguish estimated loss vs approved settlement. Never fabricate metrics.

## Phases (**CONFIRMED**)

1. Foundation (inspect repo, projects, Postgres, env vars, migrations, seed)  
2. Backend core  
3. Frontend core  
4. Integration  
5. Verification  

## Minimum tests (**CONFIRMED**)

1. Claimant can't access other's claim  
2. Officer can't process another's claim  
3. Officer sees queue  
4. Two officers can't claim same  
5. Manager approves/rejects any  
6. Officer releases own with reason  
7. Released → `PENDING_ASSIGNMENT`  
8. Customer withdraws pending  
9. Can't withdraw assigned  
10. Invalid transitions rejected  
11. Audit records created  
12. Settlement recorded correctly  

## Mandatory docs (this PR)

See root `project-overview.md`, `architecture.md`, `ai-workflow-rules.md`, `code-standards.md`, `progress-tracker.md`, `feature-specs/`, `architecture-decisions/`, `AI-WORKING-JOURNAL.md`.
