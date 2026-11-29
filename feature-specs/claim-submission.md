# Feature Spec: Claim Submission and Viewing

**Decisions:** [ADR-0011](../architecture-decisions/ADR-0011-claim-state-machine-in-domain.md) · **Architecture:** [§5](../architecture.md#5-database-design), [§7](../architecture.md#7-claim-lifecycle) · **Tickets:** 010, 011, 012, 027

## 1. Objective
Claimants report an incident (motor or property) and then track it. Staff can list and open claims according to their role.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| SUB-1 | Claimants can report an incident (submit a claim). | CONFIRMED (brief) |
| SUB-2 | Claim types: MOTOR and PROPERTY. | CONFIRMED (brief, owner) |
| SUB-3 | Claims belong to one of six markets. | CONFIRMED (brief); market list OPEN (OQ-05) |
| SUB-4 | Claimants track status and see only their own claims. | CONFIRMED (brief, owner) |
| SUB-5 | A new claim starts in `PENDING_ASSIGNMENT`. | CONFIRMED (owner) |
| SUB-6 | Claim fields: type, market, incident date, incident description, estimated loss. | CONFIRMED (owner's suggested data model) |
| SUB-7 | Each claim has a human-readable reference `CLM-<year>-<6 digits>`. | PROPOSED |
| SUB-8 | Currency is derived from the market. | PROPOSED (OQ-06) |
| SUB-9 | No type-specific fields (e.g. vehicle registration) in MVP. | PROPOSED (OQ-07) |
| SUB-10 | Managers see all claims with search/filter. Officers see the queue and their own claims. | CONFIRMED (owner) |

## 3. User stories
- As a **claimant**, I want to submit a claim with incident details so the insurer can assess it.
- As a **claimant**, I want a list of my claims with their status, and a detail page.
- As an **officer**, I want to list the claims assigned to me, filtered by status.
- As a **manager**, I want to search and filter all claims by status, type, market, officer and reference.

## 4. Acceptance criteria
1. **Given** a logged-in claimant, **when** `POST /api/claims` with valid data, **then** 201, status `PENDING_ASSIGNMENT`, a unique `claimReference`, `currency` from the market config, `claimant` = caller; audit `CLAIM_SUBMITTED`.
2. **Given** an incident date in the future, **when** submitting, **then** 400 `VALIDATION_FAILED` on `incidentDate`.
3. **Given** a market not in the configured list, **when** submitting, **then** 400 on `market`.
4. **Given** an officer or manager token, **when** `POST /api/claims`, **then** 403.
5. **Given** claimant A and claimant B's claim id, **when** A calls `GET /api/claims/{id}`, **then** 404 `CLAIM_NOT_FOUND`. *(mandatory test 1)*
6. **Given** claimant A, **when** `GET /api/claims`, **then** only A's claims are returned, newest first, paginated.
7. **Given** an officer, **when** `GET /api/claims?scope=assigned`, **then** only claims where `current_officer_id` = officer are returned (any status, including APPROVED/SETTLED/REJECTED they handled last).
8. **Given** an officer, **when** `GET /api/claims/{id}` for a claim assigned to another officer, **then** 403 `CLAIM_NOT_ASSIGNED_TO_YOU`.
9. **Given** a manager, **when** `GET /api/claims?status=UNDER_REVIEW&type=MOTOR&q=CLM-2026`, **then** matching claims across all claimants.
10. **Given** any user allowed to see a claim, **when** `GET /api/claims/{id}`, **then** `allowedActions` lists only the actions this user can perform now.

## 5. Business rules
- `estimatedLoss` > 0, ≤ 9,999,999,999.99, 2 decimals. (PROPOSED)
- `incidentDate` ≤ today (server date, UTC). No minimum age. (PROPOSED)
- `incidentDescription` 10–4000 chars. (PROPOSED)
- `market` must be one of `APP_MARKETS` codes; `currency` is taken from the same config. (PROPOSED, OQ-05, OQ-06)
- Reference generated from a DB sequence: `CLM-%d-%06d` (year of creation, sequence value). (PROPOSED)
- Documents may be uploaded right after creation (see [document-management.md](document-management.md)); submission itself is JSON only, to keep it simple. (PROPOSED)

## 6. API

### `POST /api/claims` — CLAIMANT
Request (`CreateClaimRequest`):
```json
{
  "claimType": "MOTOR",
  "market": "XX",
  "incidentDate": "2026-11-20",
  "incidentDescription": "Rear-ended at traffic lights; bumper and boot damaged.",
  "estimatedLoss": "4500.00"
}
```
Response `201`, `Location: /api/claims/{id}`, body `ClaimDetailResponse` ([README](README.md)).
Errors: 400 `VALIDATION_FAILED`, 401, 403.

### `GET /api/claims` — all roles, scoped
Query: `page`, `size`, `sort` (`createdAt|updatedAt|incidentDate|estimatedLoss`, default `createdAt,desc`), `status` (repeatable), `type`, `market`, `q` (reference prefix or claimant name, staff only), `officerId` (manager only), `scope` (`assigned` for officers; ignored for others).
Scope by role: CLAIMANT → own claims; OFFICER → `scope=assigned` (default for officers) returns own assigned claims; MANAGER → all.
Response `200`: `PageResponse<ClaimSummaryResponse>`.

### `GET /api/claims/{id}` — all roles, scoped
Response `200`: `ClaimDetailResponse`. Errors: 404 `CLAIM_NOT_FOUND`, 403 `CLAIM_NOT_ASSIGNED_TO_YOU` (officer).

### `GET /api/config/markets` — any authenticated (PROPOSED)
Response `200`: `[{ "code": "XX", "currency": "XXX" }]` — feeds the submit form dropdown.

## 7. Database implications
- `claims` table + `claim_reference_seq`; indexes for claimant lists and status filters.
- `version` column (optimistic lock) starts at 0.

## 8. Authorization
| Action | CLAIMANT | OFFICER | MANAGER |
|---|---|---|---|
| Submit | ✅ own | ❌ 403 | ❌ 403 |
| List | own only | assigned to self | all |
| View detail | own (else 404) | in queue or assigned to self (else 403) | all |

## 9. Edge cases
- Duplicate submit (double click) → two claims; frontend disables the button while pending. Idempotency keys out of scope. (PROPOSED)
- `size` > 100 → capped at 100.
- Unknown `sort` field → 400.
- Officer lists without `scope` → treated as `assigned`.

## 10. Tests
- Unit: `ClaimReferenceGenerator` format; validation of `CreateClaimRequest`.
- Integration: AC 1–10; **mandatory test 1** (claimant cannot read another claimant's claim → 404; also cannot list it).
- Frontend: submit form validation messages; list empty state.

## 11. Open questions
OQ-05 (market list), OQ-06 (currency), OQ-07 (type-specific fields).
