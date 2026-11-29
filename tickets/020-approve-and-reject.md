# 020 — Approve and reject

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:decisions`, `size:M`
- **Depends on:** [019](019-request-and-respond-to-information.md)
- **Spec / design:** [feature-specs/claim-assessment.md](../feature-specs/claim-assessment.md)

## Goal
Let the assigned officer — or any manager — approve or reject, recording the real decision maker.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/approve` (settlementAmount > 0 required) and `/reject` (reason required) for assigned officer (UNDER_REVIEW) or manager (UNDER_REVIEW or INFORMATION_REQUESTED, closing the open request — OQ-01).
- [ ] `claim_decisions` row with `decided_by` + `decided_by_role`; `claims.settlement_amount` set on approval; reject → assignment COMPLETED; audit rows.
- [ ] Optimistic lock conflict → 409 `CONCURRENT_MODIFICATION`.
- [ ] Tests: assessment spec AC 5–9 and 12, including **mandatory test 2** `ClaimAssessmentIT.officerCannotProcessAnotherOfficersClaim`, **mandatory test 5** `ManagerDecisionIT.managerCanApproveAndRejectAnyClaim`, and `InvalidTransitionIT` (mandatory test 10, API part).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
