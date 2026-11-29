# 035 — Mandatory test suite check

- **Phase:** 5
- **Labels:** `phase:5`, `area:backend`, `area:testing`, `size:S`
- **Depends on:** [024](024-claim-timeline.md)
- **Spec / design:** [code-standards.md](../code-standards.md) §8.2

## Goal
Confirm all 12 mandatory tests exist, are meaningful and pass.

## Acceptance criteria
- [ ] Each row of code-standards §8.2 maps to an existing, passing test (fill gaps now).
- [ ] `AuditTrailIT` asserts one audit row per action type from audit-log spec §3 and none on failed actions (mandatory test 11).
- [ ] `./mvnw verify` green from a clean checkout with Docker running.
- [ ] Testing status table in progress-tracker.md updated to ✅ for all 12.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
