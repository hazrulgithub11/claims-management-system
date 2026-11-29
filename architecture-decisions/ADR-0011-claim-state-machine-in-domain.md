# ADR-0011: Claim lifecycle as an explicit transition table in the domain

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** States and transitions CONFIRMED (owner). Implementation PROPOSED.

## Context
"Backend rejects invalid transitions" (CONFIRMED). Mandatory test #10 checks it. Several modules (assignments, decisions, claims) change claim status.

## Problem
Where and how should transition rules live so they are enforced once and are easy to show?

## Options considered
1. **`if` checks scattered in each service** — quick, but duplicated and easy to miss.
2. **Spring Statemachine library** — powerful, but heavy and unfamiliar; overkill for 7 states.
3. **Enum-based transition table in the domain** — `ClaimStatus` enum plus a `ClaimTransition` enum (SUBMIT, PICK_UP, RELEASE, REQUEST_INFO, PROVIDE_INFO, APPROVE, REJECT, SETTLE, WITHDRAW) with allowed `from` states; `Claim.apply(transition)` throws `InvalidStateTransitionException`. Role/ownership checks stay in application services.

## Decision
Option 3. The table in [architecture.md §7](../architecture.md#7-claim-lifecycle) is the single source; the code mirrors it exactly. All status changes go through `ClaimLifecycleService` (claims module), which other modules call. Pickup also validates via the conditional UPDATE ([ADR-0005](ADR-0005-atomic-claim-assignment.md)).

## Consequences
- A plain unit test can cover every (status × transition) pair without Spring.
- Adding a state means editing one enum and the table in architecture.md (and an ADR if it changes CONFIRMED behaviour).
