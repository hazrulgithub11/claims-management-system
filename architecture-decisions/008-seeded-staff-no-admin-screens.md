# ADR-008: Seeded staff — no staff management screens

- **Status:** Accepted (**CONFIRMED** owner)
- **Date:** 2026-11-29

## Context

Officers and managers must log in. Building HR/admin CRUD would consume scarce assessment time and is not required by the brief’s claimant/staff/manager outcomes.

## Problem

How staff accounts exist without an admin UI.

## Options

1. **Full staff management UI**  
2. **Seed migration** creating officer/manager (and optional demo claimant) with BCrypt hashes  
3. **Manual SQL only** undocumented — weak for other AI agents

## Decision

**Option 2.** Flyway seed creates staff users. README documents account emails; **passwords are defined in the seed migration** (local placeholders — never production secrets). No staff management screens in MVP.

## Consequences

- **+** Time saved for atomic assignment and lifecycle correctness  
- **+** Predictable logins for tests and walkthrough  
- **−** Cannot demo promoting users / deactivating staff in UI — say so explicitly if asked
