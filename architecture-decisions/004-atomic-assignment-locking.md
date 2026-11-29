# ADR-004: Atomic assignment via conditional update

- **Status:** Accepted (**PROPOSED** locking strategy; atomicity requirement **CONFIRMED**)
- **Date:** 2026-11-29

## Context

Officers pick up claims from a shared `PENDING_ASSIGNMENT` queue. Two officers must never both succeed. Owner requires transactions + locking/conditional update.

## Problem

Choose a concurrency control that is correct on PostgreSQL, easy to test, and explainable in a walkthrough.

## Options

1. **Pessimistic locking** — `SELECT … FOR UPDATE` on the claim row, then update  
2. **Optimistic locking** — version column; retry on conflict  
3. **Conditional update** — single `UPDATE claims SET status='UNDER_REVIEW', … WHERE id=? AND status='PENDING_ASSIGNMENT'` and require `rowsUpdated == 1`, then insert assignment in same TX  
4. **Application-level synchronized map** — incorrect under multiple instances; reject

## Decision

**Option 3 — conditional update (status guard) inside a `@Transactional` service method**, optionally reinforced by a **partial unique index** on active assignments (`claim_id` where `assignment_status = 'ACTIVE'`).

This is a form of optimistic concurrency on the status field without requiring a separate version column for this transition. Pessimistic `FOR UPDATE` remains a valid alternative if we later see write skew beyond this transition; MVP prefers the clearer “one UPDATE decides the winner” pattern.

## Consequences

- **+** Loser naturally gets 0 rows updated → map to HTTP 409  
- **+** Works correctly with concurrent requests on one Postgres  
- **+** Easy mandatory test: two parallel assigns  
- **−** All status transitions must go through services that respect the same guards  
- **−** Must include assignment insert + audit in the same transaction
