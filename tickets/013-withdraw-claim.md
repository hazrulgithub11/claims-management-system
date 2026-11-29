# 013 — Withdraw claim

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:claims`, `size:S`
- **Depends on:** [012](012-list-and-view-claims-role-scoped.md)
- **Spec / design:** [feature-specs/claim-withdrawal.md](../feature-specs/claim-withdrawal.md)

## Goal
Let a claimant withdraw their own pending claim with a reason.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/withdraw` as conditional update on `claimant_id` + `PENDING_ASSIGNMENT`; sets reason + `withdrawn_at`; audit `CLAIM_WITHDRAWN`.
- [ ] Errors per spec (400/403/404/409).
- [ ] Tests: withdrawal spec AC 1–7, including **mandatory tests 8 and 9**.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
