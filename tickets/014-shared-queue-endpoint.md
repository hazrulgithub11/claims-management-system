# 014 — Shared queue endpoint

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:assignments`, `size:S`
- **Depends on:** [012](012-list-and-view-claims-role-scoped.md)
- **Spec / design:** [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md)

## Goal
Show all officers the same queue of unassigned claims, oldest first.

## Acceptance criteria
- [ ] `GET /api/assignments/queue` (OFFICER, MANAGER) returns only PENDING_ASSIGNMENT claims sorted `createdAt asc`, with `type`/`market` filters and pagination.
- [ ] Tests: **mandatory test 3** `AssignmentQueueIT.officerSeesSharedPendingQueue` (two officers see identical results; non-pending claims excluded); claimant → 403.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
