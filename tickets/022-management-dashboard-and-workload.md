# 022 — Management dashboard and workload

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:management`, `area:reporting`, `size:S`
- **Depends on:** [020](020-approve-and-reject.md)
- **Spec / design:** [feature-specs/management-dashboard.md](../feature-specs/management-dashboard.md)

## Goal
Expose real-time status counts and per-officer workload.

## Acceptance criteria
- [ ] `GET /api/management/dashboard` (MANAGER) and `GET /api/management/workload` (MANAGER, OFFICER read-only) with DTOs exactly as spec §6; all statuses present even when zero.
- [ ] Read-only aggregate queries in `management.infrastructure`.
- [ ] Fixture-based tests assert exact numbers and role access (spec AC 1–5).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
