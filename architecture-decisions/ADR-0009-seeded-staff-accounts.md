# ADR-0009: Seeded staff accounts, no staff administration

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** "Staff via seed; no staff management screens": CONFIRMED (owner). Seeding mechanism: PROPOSED.

## Context
Officers and managers use pre-configured accounts (CONFIRMED). Claimants self-register (CONFIRMED). No real passwords or hashes may be committed (security practice; [code-standards.md](../code-standards.md)).

## Problem
How do staff accounts get into the database repeatably without committing secrets?

## Options considered
1. **Flyway SQL insert with a BCrypt hash** — simple; but a committed hash of a known password is effectively a committed password.
2. **Startup seeder (`ApplicationRunner`) active in the `dev` profile**, reading emails/passwords from environment variables, BCrypt-hashing at runtime, idempotent (insert only if email is absent).
3. **Admin screen** — explicitly out of scope.

## Decision
**Option 2.** Env vars (see [.env.example](../.env.example)): `SEED_MANAGER_EMAIL`, `SEED_MANAGER_PASSWORD`, `SEED_OFFICER1_EMAIL`, `SEED_OFFICER1_PASSWORD`, `SEED_OFFICER2_EMAIL`, `SEED_OFFICER2_PASSWORD`. Two officers are required so the concurrency and reassignment flows can be demonstrated. Optional `APP_SEED_DEMO_DATA=true` adds one demo claimant (`SEED_DEMO_CLAIMANT_*`) and a few demo claims in different statuses for the walkthrough. If a seed password variable is empty, that account is skipped with a warning (the app still starts).

## Consequences
- Each developer chooses local passwords in their own `.env` (git-ignored).
- Seeder runs only with `SPRING_PROFILES_ACTIVE=dev`; tests create their own users.
- Adding staff later means adding env vars or a future admin feature (not planned).
