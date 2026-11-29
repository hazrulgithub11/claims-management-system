# 036 — Demo script, local run check and final docs

- **Phase:** 5
- **Labels:** `phase:5`, `area:docs`, `area:testing`, `size:S`
- **Depends on:** [034](034-freshness-and-cache-invalidation.md), [035](035-mandatory-test-suite-check.md)
- **Spec / design:** [README.md](../README.md); [progress-tracker.md](../progress-tracker.md); [AI-WORKING-JOURNAL.md](../AI-WORKING-JOURNAL.md)

## Goal
Prove the app starts locally from the README and prepare the walkthrough.

## Acceptance criteria
- [ ] Fresh clone → follow README exactly → app runs; fix README if any step differs.
- [ ] `docs/demo-script.md` (or a README section): step-by-step demo covering all three roles, the concurrent-pickup story, release, info loop, manager override, settlement, reports.
- [ ] progress-tracker.md final state: done/cut tickets, known bugs, open questions still open.
- [ ] AI-WORKING-JOURNAL.md has entries for the implementation phase (facts only).
- [ ] Architecture/specs reflect what was actually built (no drift).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
