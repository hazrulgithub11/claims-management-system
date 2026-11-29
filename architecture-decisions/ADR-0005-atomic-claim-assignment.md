# ADR-0005: Atomic claim pickup with a conditional UPDATE

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** Requirement CONFIRMED (owner: "atomic assignment; two officers never both succeed"). Mechanism PROPOSED.

## Context
All officers see the same `PENDING_ASSIGNMENT` queue. Two officers may click "Pick up" on the same claim at the same moment. Exactly one must win; the other must get a clear error. Mandatory test #4 checks this.

## Problem
Which concurrency control guarantees a single winner with the least complexity and a clear story for the walkthrough?

## Options considered
1. **Conditional UPDATE (compare-and-set)**: `UPDATE claims SET status='UNDER_REVIEW', current_officer_id=:officer, version=version+1, updated_at=now() WHERE id=:id AND status='PENDING_ASSIGNMENT'` and check the affected row count (1 = won, 0 = lost). In PostgreSQL READ COMMITTED, a concurrent UPDATE waits for the first transaction's row lock and then re-evaluates the WHERE clause on the new row version, so the loser sees 0 rows (https://www.postgresql.org/docs/17/transaction-iso.html#XACT-READ-COMMITTED). One statement, no retries, no lock held across application code.
2. **Optimistic locking (`@Version`)**: load claim, check status, set fields, save; the loser gets `ObjectOptimisticLockingFailureException` at flush/commit. Correct, but the failure appears late (at commit) and must be translated; any unrelated concurrent edit also causes a failure.
3. **Pessimistic lock (`SELECT … FOR UPDATE`, `@Lock(PESSIMISTIC_WRITE)`)**: load with row lock, check, update. Correct and explicit; holds a lock for the whole service call; needs care with lock timeouts.

## Decision
**Option 1** for pickup, plus two safety nets:
- a **partial unique index** `UNIQUE (claim_id) WHERE assignment_status='ACTIVE'` on `claim_assignments`, so the database itself refuses a second active assignment;
- a `@Version` column on `claims`, incremented by the conditional UPDATE and used as optimistic locking for all other transitions (approve, reject, release, …), which load the entity and change it through the domain state machine ([ADR-0011](ADR-0011-claim-state-machine-in-domain.md)).

Flow (one `@Transactional` method in `AssignmentService`): conditional update → if 0 rows: re-read to decide `404` (no such claim) or `409 CLAIM_ALREADY_ASSIGNED` / `409 INVALID_STATE_TRANSITION` → if 1 row: insert ACTIVE assignment + audit row → commit. The JPA `@Modifying(clearAutomatically = true, flushAutomatically = true)` query is used so the persistence context does not hold a stale claim.

Optimistic lock failures on other transitions map to `409` with code `CONCURRENT_MODIFICATION`.

## Consequences
- Simple to explain: "the database decides, in one statement".
- Test: two threads (`CountDownLatch`/`ExecutorService`) call pickup on the same claim against Testcontainers PostgreSQL; exactly one 200, one 409, exactly one ACTIVE assignment row.
- Manager reassign uses the same pattern with `WHERE current_officer_id = :expectedOfficer AND status IN (…)`.
