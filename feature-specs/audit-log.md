# Feature Spec: Audit Log and Claim Timeline

**Decisions:** [ADR-0012](../architecture-decisions/ADR-0012-audit-log-same-transaction.md) · **Tickets:** 009, 024

## 1. Objective
Record who did what, when, and why for every significant action, and show a claim's history as a timeline.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| AUD-1 | Audit actor, timestamp and reasons for actions. | CONFIRMED (owner) |
| AUD-2 | Release keeps assignment history with actor and timestamp. | CONFIRMED (owner) |
| AUD-3 | The actual decision maker is always recorded. | CONFIRMED (owner) |
| AUD-4 | Claimants track status (timeline on claim detail). | CONFIRMED (brief: "track their claim"); timeline format PROPOSED |
| AUD-5 | Claimant timeline hides staff-internal details (officer names, release/reassign reasons). | PROPOSED (OQ-10) |
| AUD-6 | Audit rows are append-only. | PROPOSED |

## 3. Audit actions (single source)

| Action | Entity | `details` (jsonb) | Visible to claimant? |
|---|---|---|---|
| `USER_REGISTERED` | USER | `{ "email" }` | n/a |
| `CLAIM_SUBMITTED` | CLAIM | `{ "toStatus":"PENDING_ASSIGNMENT", "claimType", "estimatedLoss" }` | yes |
| `DOCUMENT_UPLOADED` | CLAIM | `{ "documentId", "fileName" }` | yes |
| `CLAIM_ASSIGNED` | CLAIM | `{ "fromStatus", "toStatus", "officerId" }` | yes, as "A claims officer started reviewing your claim" |
| `CLAIM_RELEASED` | CLAIM | `{ "fromStatus", "toStatus", "officerId", "reason" }` | yes, as "Your claim is waiting for an officer"; reason hidden |
| `CLAIM_REASSIGNED` | CLAIM | `{ "fromOfficerId", "toOfficerId", "reason" }` | no |
| `INFORMATION_REQUESTED` | CLAIM | `{ "fromStatus", "toStatus", "requestId", "message" }` | yes, with message |
| `INFORMATION_PROVIDED` | CLAIM | `{ "fromStatus", "toStatus", "requestId", "documentIds" }` | yes |
| `CLAIM_APPROVED` | CLAIM | `{ "fromStatus", "toStatus", "settlementAmount", "decidedByRole", "note", "closedRequestId?" }` | yes, with amount |
| `CLAIM_REJECTED` | CLAIM | `{ "fromStatus", "toStatus", "reason", "decidedByRole", "closedRequestId?" }` | yes, with reason |
| `CLAIM_SETTLED` | CLAIM | `{ "fromStatus", "toStatus", "settlementAmount", "note" }` | yes |
| `CLAIM_WITHDRAWN` | CLAIM | `{ "fromStatus", "toStatus", "reason" }` | yes |

Login success/failure is **not** audited in MVP (PROPOSED; can be added).

## 4. User stories
- As a **claimant**, I want to see what has happened to my claim and when.
- As a **manager**, I want the full history of a claim, including who released or reassigned it and why.

## 5. Acceptance criteria
1. **Given** any action in §3, **when** it succeeds, **then** exactly one audit row exists with correct `action`, `actor_id`, `actor_role`, `created_at` and `details`. *(mandatory test 11)*
2. **Given** an action that fails (validation, 403, 409), **then** no audit row is written (same transaction rolled back).
3. **Given** a manager or the assigned officer, **when** `GET /api/claims/{id}/timeline`, **then** all CLAIM events for that claim, oldest first, with actor names and reasons.
4. **Given** the claim's claimant, **when** calling the timeline, **then** only claimant-visible events, with staff names replaced by "Claims officer" and hidden reasons removed.
5. **Given** another claimant, **then** 404.

## 6. API
### `GET /api/claims/{id}/timeline` — role-scoped like claim view
```json
[
  { "id": 101, "action": "CLAIM_SUBMITTED", "at": "2026-11-21T02:15:00Z",
    "actor": { "id": 7, "name": "Aisha Rahman", "role": "CLAIMANT" },
    "summary": "Claim submitted", "details": { "toStatus": "PENDING_ASSIGNMENT" } },
  { "id": 102, "action": "CLAIM_ASSIGNED", "at": "...",
    "actor": { "id": null, "name": "Claims officer", "role": "OFFICER" },
    "summary": "A claims officer started reviewing your claim", "details": { "toStatus": "UNDER_REVIEW" } }
]
```
`summary` is built by the backend so all clients show the same text.

## 7. Database implications
`audit_log` table, index `(entity_type, entity_id, created_at)`. `AuditLogRepository` has no update/delete methods. Optionally (not MVP) a DB trigger that blocks UPDATE/DELETE.

## 8. Authorization
Timeline: claimant (own, filtered), officer (queue claim or assigned), manager (all). No general audit search endpoint in MVP.

## 9. Edge cases
- `actor_id` null is allowed for system actions (e.g. seeder) — none in MVP user flows.
- `details` must never contain passwords, tokens or file contents.

## 10. Tests
**Mandatory 11**: for each action in §3, assert the row; failed action → no row; claimant timeline filtering.

## 11. Open questions
OQ-10.
