# 026 — Role layouts and navigation

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `size:S`
- **Depends on:** [025](025-frontend-auth-context-login-register-guards.md)
- **Spec / design:** [architecture.md](../architecture.md) §4, §4.1

## Goal
Create the three role layouts with navigation for every planned route.

## Acceptance criteria
- [ ] `ClaimantLayout`, `OfficerLayout`, `ManagerLayout` with sidebar/topbar nav for the routes in architecture.md §4.1, user menu with logout.
- [ ] Shared components: `StatusBadge` (one colour per status), `ConfirmDialog` with optional required reason field, `EmptyState`, `ErrorState` (retry), `PageHeader`, `Money`.
- [ ] Neutral, responsive design; no brand assets.
- [ ] `npm run build` passes.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
