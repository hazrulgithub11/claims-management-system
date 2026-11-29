# 004 — Dev seeder for staff accounts

- **Phase:** 1
- **Labels:** `phase:1`, `area:backend`, `area:auth`, `size:S`
- **Depends on:** [003](003-flyway-baseline-schema.md)
- **Spec / design:** [feature-specs/auth-and-authorization.md](../feature-specs/auth-and-authorization.md); [architecture-decisions/ADR-0009-seeded-staff-accounts.md](../architecture-decisions/ADR-0009-seeded-staff-accounts.md)

## Goal
Create manager and two officer accounts at startup from env vars, without committing passwords.

## Acceptance criteria
- [ ] `StaffSeeder` (`ApplicationRunner`, `@Profile("dev")`) reads `SEED_*` env vars, BCrypt-hashes passwords, inserts each account only if the email does not exist.
- [ ] Empty password → account skipped with a WARN log; app still starts.
- [ ] Optional `APP_SEED_DEMO_DATA=true` creates the demo claimant and a few demo claims in different statuses through the domain services (only after Phase 2 services exist; until then only the claimant).
- [ ] Running the app twice leaves exactly one row per seeded email (test or manual check recorded in tracker).
- [ ] No password or hash appears in git or logs.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
