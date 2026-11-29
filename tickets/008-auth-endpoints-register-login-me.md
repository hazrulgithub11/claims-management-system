# 008 — Auth endpoints: register, login, me

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:auth`, `size:S`
- **Depends on:** [004](004-dev-seeder-for-staff-accounts.md), [007](007-security-configuration-jwt-resource-server-bcrypt-cors.md), [009](009-audit-module.md)
- **Spec / design:** [feature-specs/auth-and-authorization.md](../feature-specs/auth-and-authorization.md)

## Goal
Implement claimant registration, login for all users, and current-user endpoint.

## Acceptance criteria
- [ ] Endpoints, DTOs, validation and error codes exactly as auth spec §6.
- [ ] Email trimmed + lower-cased; duplicate → 409 `EMAIL_ALREADY_REGISTERED` (also on DB unique violation).
- [ ] Register always creates CLAIMANT; `role` in body ignored.
- [ ] Login failures (unknown email, wrong password, inactive) → identical 401 `INVALID_CREDENTIALS`.
- [ ] Audit `USER_REGISTERED` written in the same transaction.
- [ ] Integration tests cover auth spec AC 1–8.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
