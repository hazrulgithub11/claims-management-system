# 016 — Release claim

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:assignments`, `size:S`
- **Depends on:** [015](015-atomic-pickup.md)
- **Spec / design:** [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md)

## Goal
Let an officer hand their own claim back to the queue with a reason.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/release` (OFFICER, own claim, UNDER_REVIEW only): status → PENDING_ASSIGNMENT, `current_officer_id` null, assignment → RELEASED with `released_at` + `release_reason`, audit `CLAIM_RELEASED`.
- [ ] Other officer → 403; blank reason → 400; wrong status → 409.
- [ ] Tests: **mandatory tests 6 and 7** in `ReleaseClaimIT`; re-pickup creates a new ACTIVE row and keeps the RELEASED row (AC 8).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
