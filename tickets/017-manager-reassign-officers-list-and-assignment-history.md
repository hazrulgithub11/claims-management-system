# 017 — Manager reassign, officers list and assignment history

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:assignments`, `area:users`, `size:S`
- **Depends on:** [015](015-atomic-pickup.md)
- **Spec / design:** [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md)

## Goal
Let managers move claims between officers and see assignment history.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/reassign` (MANAGER) with conditional update on expected current officer; old assignment → REASSIGNED, new ACTIVE with `assigned_by` = manager; audit `CLAIM_REASSIGNED`.
- [ ] Target validation → 400 `INVALID_REASSIGNMENT_TARGET`.
- [ ] `GET /api/users/officers` (MANAGER) with `activeClaims` counts.
- [ ] `GET /api/claims/{id}/assignments` history, newest first.
- [ ] Tests: assignment spec AC 9–12.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
