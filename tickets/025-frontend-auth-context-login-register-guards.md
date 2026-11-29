# 025 — Frontend auth: context, login, register, guards

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:auth`, `size:S`
- **Depends on:** [006](006-frontend-scaffold-vite-tailwind-4-shadcn-ui-router-tanstack-query.md), [008](008-auth-endpoints-register-login-me.md)
- **Spec / design:** [feature-specs/auth-and-authorization.md](../feature-specs/auth-and-authorization.md); [architecture.md](../architecture.md) §4.2

## Goal
Let users register/log in and route them by role.

## Acceptance criteria
- [ ] `AuthContext` with `user`, `token`, `login`, `logout`; token in memory mirrored to `sessionStorage`; `/api/auth/me` on load to restore.
- [ ] Axios interceptor adds `Authorization`; on 401 clears auth and redirects to `/login`.
- [ ] Login and Register pages (react-hook-form + zod, limits identical to backend); server errors shown from ProblemDetail.
- [ ] `RequireRole` guard; `/` redirects to role home.
- [ ] Manual check recorded in tracker: register → claimant home; seeded officer → officer home; manager → manager home; expired token → login.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
