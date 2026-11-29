# 021 — Settle

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:decisions`, `size:S`
- **Depends on:** [020](020-approve-and-reject.md)
- **Spec / design:** [feature-specs/claim-assessment.md](../feature-specs/claim-assessment.md)

## Goal
Let the assigned officer mark an approved claim as settled.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/settle` (assigned officer, APPROVED only): status SETTLED, `settled_at/by` set, amount unchanged, assignment COMPLETED, audit `CLAIM_SETTLED`.
- [ ] Manager → 403.
- [ ] Tests: assessment spec AC 10–11; **mandatory test 12** `SettlementIT.settlementAmountRecordedCorrectly` (amount on decision row and claim equal the approved amount; status SETTLED; settled_by = officer).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
