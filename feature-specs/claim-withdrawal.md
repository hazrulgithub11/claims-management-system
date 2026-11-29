# Feature Spec: Claim Withdrawal

**Architecture:** [§7](../architecture.md#7-claim-lifecycle) · **Tickets:** 013, 028

## 1. Objective
Let a claimant withdraw their own claim before anyone has started working on it, with a reason, without deleting it.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| WD-1 | Claimant can withdraw only their own claim. | CONFIRMED (owner) |
| WD-2 | Only while status is `PENDING_ASSIGNMENT`. | CONFIRMED (owner) |
| WD-3 | Reason is mandatory. | CONFIRMED (owner) |
| WD-4 | `WITHDRAWN` is terminal; the claim is kept, not deleted. | CONFIRMED (owner) |
| WD-5 | A claim released back to the queue can be withdrawn. | CONFIRMED (owner) |

## 3. User stories
- As a **claimant**, I want to withdraw a claim I no longer need, so it is not processed.
- As **staff**, I want withdrawn claims to stay visible with the reason, for audit.

## 4. Acceptance criteria
1. **Given** claimant C's `PENDING_ASSIGNMENT` claim, **when** C calls withdraw with a reason, **then** 200, status `WITHDRAWN`, `withdrawal_reason` and `withdrawn_at` set, audit `CLAIM_WITHDRAWN`. *(mandatory test 8)*
2. **Given** C's claim in `UNDER_REVIEW` (or any other status), **when** C withdraws, **then** 409 `INVALID_STATE_TRANSITION` and nothing changes. *(mandatory test 9)*
3. **Given** another claimant's claim, **when** withdrawing, **then** 404.
4. **Given** an officer or manager, **when** withdrawing, **then** 403.
5. **Given** a blank reason, **then** 400.
6. **Given** a claim that was picked up and then released, **when** C withdraws, **then** 200.
7. **Given** a `WITHDRAWN` claim, **when** an officer tries to pick it up, **then** 409; it no longer appears in the queue.

## 5. Business rules
- Implemented as a conditional update `WHERE id=:id AND claimant_id=:me AND status='PENDING_ASSIGNMENT'` (same race-safety as pickup; withdrawal and pickup cannot both succeed). (PROPOSED)
- Reason 5–1000 chars. (PROPOSED)
- Withdrawn claims are excluded from open exposure in reports.

## 6. API
### `POST /api/claims/{id}/withdraw` — CLAIMANT (owner)
Request: `{ "reason": "Repaired privately; no longer claiming." }`
Response `200`: `ClaimDetailResponse` (status `WITHDRAWN`).
Errors: 400 `VALIDATION_FAILED`, 403 (staff), 404 `CLAIM_NOT_FOUND`, 409 `INVALID_STATE_TRANSITION`.

## 7. Database implications
`claims.withdrawal_reason`, `claims.withdrawn_at`. No delete statements anywhere for claims.

## 8. Authorization
CLAIMANT owner only. Staff → 403. Other claimant → 404.

## 9. Edge cases
- Withdraw and pickup at the same instant → one 200, one 409 (test with two threads, optional).
- Frontend shows the Withdraw button only when `allowedActions` contains `WITHDRAW`; the server still checks.

## 10. Tests
**Mandatory 8** (withdraw pending), **9** (cannot withdraw assigned), plus AC 3–6.

## 11. Open questions
None.
