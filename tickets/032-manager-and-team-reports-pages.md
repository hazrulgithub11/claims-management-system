# 032 — Manager and team reports pages

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:management`, `area:reporting`, `size:S`
- **Depends on:** [031](031-manager-claims-search-and-claim-actions.md), [023](023-performance-and-liability-exposure.md)
- **Spec / design:** [feature-specs/management-dashboard.md](../feature-specs/management-dashboard.md); [feature-specs/reporting-and-liability-exposure.md](../feature-specs/reporting-and-liability-exposure.md)

## Goal
Show workload, performance and liability exposure.

## Acceptance criteria
- [ ] Workload page: table per officer + pending queue count.
- [ ] Performance page: table per person + team totals; date range filter; nulls shown as "—".
- [ ] Liability page: totals per currency, clear labels distinguishing estimated loss vs approved settlement; group by market/type.
- [ ] Tables first; charts only if time remains (optional).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
