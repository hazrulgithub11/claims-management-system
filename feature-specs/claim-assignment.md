# Feature Spec: Claim Assignment (queue, pickup, release, reassign)

**Decisions:** [ADR-0005](../architecture-decisions/ADR-0005-atomic-claim-assignment.md) · **Architecture:** [§7](../architecture.md#7-claim-lifecycle), [§9](../architecture.md#9-atomic-pickup-sequence) · **Tickets:** 014, 015, 016, 017, 029, 031

## 1. Objective
Give officers one shared queue of unassigned claims, let exactly one officer pick up each claim, let officers hand a claim back with a reason, and let managers move claims between officers — with full history.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| ASG-1 | Claims staff pick up incoming claims. | CONFIRMED (brief) |
| ASG-2 | All officers see the same `PENDING_ASSIGNMENT` queue. | CONFIRMED (owner) |
| ASG-3 | Pickup is atomic: two officers never both succeed. | CONFIRMED (owner) |
| ASG-4 | Officers process only claims assigned to themselves. | CONFIRMED (owner) |
| ASG-5 | Officer can release only their own claim, with a mandatory reason; claim returns to `PENDING_ASSIGNMENT`; history kept with actor and timestamp. | CONFIRMED (owner) |
| ASG-6 | Managers reassign claims between officers. | CONFIRMED (owner) |
| ASG-7 | Release allowed only from `UNDER_REVIEW`. | CONFIRMED (owner lifecycle); release from `INFORMATION_REQUESTED` OPEN (OQ-03, default: not allowed) |
| ASG-8 | Reassign allowed from `UNDER_REVIEW` and `INFORMATION_REQUESTED`; status unchanged. | PROPOSED |
| ASG-9 | Queue is ordered oldest first (first in, first out). | PROPOSED |
| ASG-10 | Managers do not pick up claims themselves; they reassign. Direct assignment of a queued claim by a manager is not in MVP. | PROPOSED |

## 3. User stories
- As an **officer**, I want to see all unassigned claims, oldest first, so I can pick up the next one.
- As an **officer**, I want to pick up a claim and be told clearly if someone else got it first.
- As an **officer**, I want to release a claim I cannot handle, with a reason, so another officer can take it.
- As a **manager**, I want to move a claim from one officer to another to balance workload.
- As a **manager**, I want to see who handled a claim and when.

## 4. Acceptance criteria
1. **Given** claims in several statuses, **when** an officer calls `GET /api/assignments/queue`, **then** only `PENDING_ASSIGNMENT` claims are returned, oldest `createdAt` first. *(mandatory test 3)*
2. **Given** a `PENDING_ASSIGNMENT` claim, **when** an officer calls `POST /api/claims/{id}/assign`, **then** 200, status `UNDER_REVIEW`, `currentOfficer` = caller, one ACTIVE assignment row with `assigned_by` = caller, audit `CLAIM_ASSIGNED`.
3. **Given** two officers calling assign on the same claim concurrently, **then** exactly one gets 200 and the other gets 409 `CLAIM_ALREADY_ASSIGNED`; exactly one ACTIVE assignment row exists. *(mandatory test 4)*
4. **Given** a claim in any status other than `PENDING_ASSIGNMENT` (e.g. WITHDRAWN), **when** assign is called, **then** 409 (`CLAIM_ALREADY_ASSIGNED` if it is UNDER_REVIEW/INFORMATION_REQUESTED/APPROVED, else `INVALID_STATE_TRANSITION`).
5. **Given** officer A's `UNDER_REVIEW` claim, **when** A calls release with reason, **then** 200, status `PENDING_ASSIGNMENT`, `currentOfficer` null, assignment row → RELEASED with `released_at` and `release_reason`, audit `CLAIM_RELEASED` with the reason. *(mandatory tests 6, 7)*
6. **Given** officer A's claim, **when** officer B calls release, **then** 403 `CLAIM_NOT_ASSIGNED_TO_YOU`.
7. **Given** a release request with blank reason, **then** 400 `VALIDATION_FAILED`.
8. **Given** a released claim, **when** any officer picks it up, **then** a **new** ACTIVE assignment row is created and the old RELEASED row is kept.
9. **Given** officer A's `UNDER_REVIEW` claim, **when** a manager calls reassign to officer B with a reason, **then** 200, `currentOfficer` = B, A's row → REASSIGNED (`released_at` set, `release_reason` = manager's reason), new ACTIVE row for B with `assigned_by` = manager, audit `CLAIM_REASSIGNED`.
10. **Given** reassign to the same officer, an inactive user, or a non-officer, **then** 400 `INVALID_REASSIGNMENT_TARGET`.
11. **Given** an officer token, **when** calling reassign, **then** 403.
12. **Given** a manager, **when** `GET /api/claims/{id}/assignments`, **then** the full history, newest first.

## 5. Business rules
- Pickup uses the conditional UPDATE described in ADR-0005; never "read then write" in Java for pickup.
- A claim has at most one ACTIVE assignment (DB partial unique index).
- `claims.current_officer_id` always equals the ACTIVE assignment's officer (both updated in the same transaction).
- Reasons: 5–1000 chars. (PROPOSED)
- When a claim becomes REJECTED or SETTLED, its ACTIVE assignment becomes COMPLETED (done by the decisions module via the assignments service). `current_officer_id` keeps the last officer for reporting. (PROPOSED)
- Reassign is concurrency-safe: conditional update `WHERE id=:id AND current_officer_id=:expectedOldOfficer AND status IN ('UNDER_REVIEW','INFORMATION_REQUESTED')`; 0 rows → 409 `CONCURRENT_MODIFICATION`.

## 6. API

### `GET /api/assignments/queue` — OFFICER, MANAGER
Query: `page`, `size`, `type`, `market`. Response `200`: `PageResponse<ClaimSummaryResponse>` (sorted `createdAt,asc`, not overridable).

### `POST /api/claims/{id}/assign` — OFFICER (self-pickup, no body)
Response `200`: `ClaimDetailResponse`. Errors: 404 `CLAIM_NOT_FOUND`, 409 `CLAIM_ALREADY_ASSIGNED`, 409 `INVALID_STATE_TRANSITION`, 403 (non-officer).

### `POST /api/claims/{id}/release` — OFFICER (own claim)
Request: `{ "reason": "Conflict of interest: I know the claimant." }`
Response `200`: `ClaimDetailResponse`. Errors: 400, 403 `CLAIM_NOT_ASSIGNED_TO_YOU`, 404, 409 `INVALID_STATE_TRANSITION`.

### `POST /api/claims/{id}/reassign` — MANAGER
Request: `{ "officerId": 5, "reason": "Balancing workload." }` (reason PROPOSED mandatory for traceability)
Response `200`: `ClaimDetailResponse`. Errors: 400 `INVALID_REASSIGNMENT_TARGET` / `VALIDATION_FAILED`, 403, 404, 409 `INVALID_STATE_TRANSITION` / `CONCURRENT_MODIFICATION`.

### `GET /api/claims/{id}/assignments` — OFFICER (claim in queue or own), MANAGER
Response `200`:
```json
[
  { "id": 11, "officer": { "id": 5, "name": "Officer Two" }, "assignedBy": { "id": 2, "name": "Manager" },
    "assignedAt": "2026-11-22T08:00:00Z", "releasedAt": null, "releaseReason": null, "assignmentStatus": "ACTIVE" },
  { "id": 9, "officer": { "id": 3, "name": "Officer One" }, "assignedBy": { "id": 3, "name": "Officer One" },
    "assignedAt": "2026-11-21T03:00:00Z", "releasedAt": "2026-11-22T08:00:00Z", "releaseReason": "Balancing workload.", "assignmentStatus": "REASSIGNED" }
]
```

### `GET /api/users/officers` — MANAGER
Response `200`: `[{ "id": 3, "name": "Officer One", "email": "...", "activeClaims": 4 }]` (active officers only; `activeClaims` = UNDER_REVIEW + INFORMATION_REQUESTED + APPROVED-not-settled assigned to them).

## 7. Database implications
- `claim_assignments` with partial unique index `(claim_id) WHERE assignment_status='ACTIVE'`; index `(officer_id, assignment_status)`.
- `claims.current_officer_id`, `claims.version`, CHECK constraints tying status to officer presence.

## 8. Authorization
| Action | CLAIMANT | OFFICER | MANAGER |
|---|---|---|---|
| View queue | ❌ | ✅ | ✅ |
| Pick up | ❌ | ✅ (self) | ❌ (ASG-10) |
| Release | ❌ | ✅ own only | ❌ (uses reassign) |
| Reassign | ❌ | ❌ | ✅ |
| View history | ❌ | queue/own claims | ✅ |
| List officers | ❌ | ❌ | ✅ |

## 9. Edge cases
- Claimant withdraws at the same moment an officer picks up: both are conditional on `status='PENDING_ASSIGNMENT'`; exactly one wins; the other gets 409.
- Officer deactivated while holding claims: claims stay assigned; manager reassigns. (PROPOSED)
- Release of an `INFORMATION_REQUESTED` claim → 409 by default (OQ-03).
- Queue empty → 200 with empty `content`; frontend shows empty state.

## 10. Tests
- **Mandatory 3** (officer sees queue), **4** (concurrent pickup: two threads, `CountDownLatch`, Testcontainers PostgreSQL — not H2), **6** (release own with reason), **7** (released → PENDING_ASSIGNMENT, history kept).
- Release by another officer → 403; reassign by officer → 403; reassign happy path keeps history.
- Unit: assignment status changes; reason validation.

## 11. Open questions
OQ-03 (release while waiting for information), OQ-09 (teams).
