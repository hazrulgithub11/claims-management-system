# Feature Spec: Claim Assessment (information requests, approve, reject, settle)

**Decisions:** [ADR-0011](../architecture-decisions/ADR-0011-claim-state-machine-in-domain.md), [ADR-0012](../architecture-decisions/ADR-0012-audit-log-same-transaction.md) · **Architecture:** [§7](../architecture.md#7-claim-lifecycle) · **Tickets:** 019, 020, 021, 028, 030, 031

## 1. Objective
Let the assigned officer assess a claim — ask the claimant for more information, review the reply, approve with a settlement amount or reject with a reason, then mark approved claims as settled. Let managers approve or reject any claim. Let claimants see and answer information requests and see decisions.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| ASM-1 | Staff review and assess claims and progress them to settlement or rejection. | CONFIRMED (brief) |
| ASM-2 | Claimants provide additional information when asked and receive decisions. | CONFIRMED (brief) |
| ASM-3 | Officer (assigned only) can request information, review responses, approve/reject, record settlement amount, mark settled. | CONFIRMED (owner) |
| ASM-4 | Manager can approve/reject **any** claim; the actual decision maker is recorded. | CONFIRMED (owner) |
| ASM-5 | Manager does not request information or settle. | CONFIRMED (owner: "don't assume") |
| ASM-6 | Settlement amount is recorded at approval; settle marks the claim SETTLED without changing the amount. | PROPOSED (OQ-02) |
| ASM-7 | Rejection reason is mandatory; approval note optional. | PROPOSED (OQ-12) |
| ASM-8 | Manager may approve/reject a claim that is `INFORMATION_REQUESTED` (override); this closes the open request. | PROPOSED (OQ-01) |
| ASM-9 | Claimant may attach documents to an information response. | PROPOSED |

## 3. User stories
- As an **officer**, I want to ask the claimant a specific question so I can complete the assessment.
- As a **claimant**, I want to see what is being asked and reply with text and files.
- As an **officer**, I want to approve a claim with a settlement amount, or reject it with a reason.
- As an **officer**, I want to mark an approved claim as settled once payment is arranged.
- As a **manager**, I want to approve or reject any claim when needed, and have my name recorded as the decision maker.
- As a **claimant**, I want to see the decision and the reason.

## 4. Acceptance criteria
1. **Given** officer A's `UNDER_REVIEW` claim, **when** A calls request-information with a message, **then** 200, status `INFORMATION_REQUESTED`, an OPEN information request, audit `INFORMATION_REQUESTED`.
2. **Given** officer B (not assigned), **when** B calls request-information / approve / reject / settle on A's claim, **then** 403 `CLAIM_NOT_ASSIGNED_TO_YOU`. *(mandatory test 2)*
3. **Given** an `INFORMATION_REQUESTED` claim owned by claimant C, **when** C calls respond-information with text, **then** 200, status `UNDER_REVIEW`, request → RESPONDED with `responded_at/by`, audit `INFORMATION_PROVIDED`.
4. **Given** another claimant, **when** they respond on C's claim, **then** 404.
5. **Given** officer A's `UNDER_REVIEW` claim, **when** A approves with `settlementAmount` "3800.00", **then** 200, status `APPROVED`, `claims.settlement_amount` = 3800.00, a decision row (APPROVED, amount, `decided_by` = A, `decided_by_role` = OFFICER), audit `CLAIM_APPROVED`.
6. **Given** approve without amount or amount ≤ 0, **then** 400 `VALIDATION_FAILED`.
7. **Given** officer A's `UNDER_REVIEW` claim, **when** A rejects with a reason, **then** 200, status `REJECTED`, decision row with reason, assignment → COMPLETED, audit `CLAIM_REJECTED`.
8. **Given** any `UNDER_REVIEW` claim assigned to any officer, **when** a manager approves or rejects, **then** 200 and the decision row has `decided_by` = manager, `decided_by_role` = MANAGER. *(mandatory test 5)*
9. **Given** an `INFORMATION_REQUESTED` claim, **when** a manager approves/rejects, **then** 200 and the open request's status becomes `CLOSED` (audit detail `closedByDecision: true`). **When** an officer tries the same, **then** 409 `INVALID_STATE_TRANSITION`.
10. **Given** officer A's `APPROVED` claim, **when** A calls settle, **then** 200, status `SETTLED`, `settled_at/by` set, `settlement_amount` unchanged, assignment → COMPLETED, audit `CLAIM_SETTLED`. *(mandatory test 12)*
11. **Given** a manager, **when** calling request-information or settle, **then** 403.
12. **Given** a claim in a state not allowed for the action (e.g. approve a `PENDING_ASSIGNMENT` or `SETTLED` claim), **then** 409 `INVALID_STATE_TRANSITION`. *(mandatory test 10)*

## 5. Business rules
- Only one OPEN information request per claim (DB partial unique index).
- Information request status values: `OPEN`, `RESPONDED`, `CLOSED` (closed by a manager decision). (PROPOSED — add `CLOSED` to the CHECK constraint)
- Messages: request 5–2000 chars; response 1–4000 chars; reject reason 5–1000 chars; approval note ≤ 1000 chars.
- `settlementAmount` > 0, 2 decimals; may exceed `estimatedLoss` (the estimate is the claimant's). (PROPOSED)
- Decisions are immutable rows; a claim has at most one decision in MVP (no appeal/reopen). (PROPOSED)
- All actions run in one transaction with their audit row.

## 6. API

### `POST /api/claims/{id}/request-information` — OFFICER (assigned)
Request: `{ "message": "Please upload the police report and two photos of the damage." }`
Response `200`: `ClaimDetailResponse` (with `openInformationRequest`). Errors: 400, 403, 404, 409.

### `POST /api/claims/{id}/respond-information` — CLAIMANT (owner)
Request: `{ "message": "Police report attached." , "documentIds": [31, 32] }` — `documentIds` optional; they must be documents the claimant already uploaded to this claim (see document spec), and get linked to the request.
Response `200`: `ClaimDetailResponse`. Errors: 400, 404, 409 (no open request / wrong status).

### `GET /api/claims/{id}/information-requests` — role-scoped (same rules as viewing the claim)
Response `200`:
```json
[{ "id": 4, "requestMessage": "...", "requestedBy": { "id": 3, "name": "Officer One" }, "requestedAt": "...",
   "responseMessage": "...", "respondedAt": "...", "status": "RESPONDED", "documents": [{ "id": 31, "fileName": "police-report.pdf" }] }]
```
For CLAIMANT callers `requestedBy.name` is "Claims officer" (OQ-10).

### `POST /api/claims/{id}/approve` — OFFICER (assigned) or MANAGER
Request: `{ "settlementAmount": "3800.00", "note": "Repair quote verified." }`
Response `200`: `ClaimDetailResponse`. Errors: 400, 403, 404, 409.

### `POST /api/claims/{id}/reject` — OFFICER (assigned) or MANAGER
Request: `{ "reason": "Incident occurred before policy start date." }`
Response `200`: `ClaimDetailResponse`. Errors: 400, 403, 404, 409.

### `POST /api/claims/{id}/settle` — OFFICER (assigned)
Request: `{ "note": "Payment reference ABC-123" }` (optional body)
Response `200`: `ClaimDetailResponse`. Errors: 403, 404, 409.

### Decision in `ClaimDetailResponse`
Add field `decision`: `{ "decision": "APPROVED", "reason": "...", "settlementAmount": "3800.00", "decidedBy": { "id": 2, "name": "Manager" }, "decidedByRole": "MANAGER", "decidedAt": "..." }` or `null`. For CLAIMANT callers `decidedBy` is omitted (OQ-10).

## 7. Database implications
- `claim_information_requests` (+ `CLOSED` status), partial unique index on OPEN.
- `claim_documents.information_request_id` nullable FK.
- `claim_decisions` with `decided_by_role`; `claims.settlement_amount`, `settled_at`, `settled_by`.

## 8. Authorization
| Action | CLAIMANT | OFFICER | MANAGER |
|---|---|---|---|
| Request info | ❌ | assigned only | ❌ 403 |
| Respond info | owner only (else 404) | ❌ | ❌ |
| Approve / reject | ❌ | assigned only, from UNDER_REVIEW | any, from UNDER_REVIEW or INFORMATION_REQUESTED |
| Settle | ❌ | assigned only | ❌ 403 |

## 9. Edge cases
- Officer approves while the manager rejects the same claim at the same time → optimistic lock (`@Version`) → second gets 409 `CONCURRENT_MODIFICATION`.
- Claimant responds while a manager decides → one wins (version); the other gets 409.
- Officer released the claim after requesting info → not possible by default (OQ-03).
- Settlement amount with more than 2 decimals → 400.

## 10. Tests
- **Mandatory 2** (officer can't process another officer's claim), **5** (manager approves/rejects any), **10** (invalid transitions rejected — unit test of the full status × transition matrix + one API-level check), **12** (settlement recorded correctly: amount on decision and claim, SETTLED status, settled_by/at).
- Info loop round-trip: request → respond → back to UNDER_REVIEW.
- Manager cannot request info or settle.

## 11. Open questions
OQ-01, OQ-02, OQ-10, OQ-12.
