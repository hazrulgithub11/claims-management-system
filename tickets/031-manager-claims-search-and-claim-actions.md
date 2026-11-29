# 031 — Manager: claims search and claim actions

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:management`, `area:decisions`, `size:S`
- **Depends on:** [026](026-role-layouts-and-navigation.md), [017](017-manager-reassign-officers-list-and-assignment-history.md), [020](020-approve-and-reject.md), [022](022-management-dashboard-and-workload.md)
- **Spec / design:** [feature-specs/management-dashboard.md](../feature-specs/management-dashboard.md); [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md); [feature-specs/claim-assessment.md](../feature-specs/claim-assessment.md)

## Goal
Let managers find any claim and act on it.

## Acceptance criteria
- [ ] Summary page: status counts, open claims, oldest pending, outstanding exposure per currency (from dashboard).
- [ ] All claims page: search by reference/claimant, filters (status, type, market, officer), pagination.
- [ ] Claim detail: same read view as officer + Approve/Reject (any eligible claim) + Reassign dialog (officer dropdown from `/api/users/officers`, reason).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
