# ADR-0012: Audit log written synchronously in the same transaction

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** "Audit actor / timestamp / reasons" CONFIRMED (owner). Mechanism PROPOSED.

## Context
Every significant action must record who did it, when, and the reason where one is given (CONFIRMED). Mandatory test #11 checks audit records. The claim timeline shown to users is built from the same data.

## Problem
How to make sure audit entries are never missing and never describe changes that were rolled back?

## Options considered
1. **Hibernate Envers** — automatic entity revision history; records *what* changed but not business intent ("released because …"); extra tables.
2. **Async events to an audit writer** — decoupled; but entries can be lost or written for rolled-back changes unless an outbox is used.
3. **Explicit `AuditService.record(...)` call inside the same `@Transactional` use case** — simple, business-level actions, atomic with the change.

## Decision
Option 3. `audit_log` row per action with `entity_type`, `entity_id`, `action`, `actor_id`, `actor_role`, `details` (jsonb: e.g. `fromStatus`, `toStatus`, `reason`, `officerId`, `amount`), `created_at`. Append-only (the repository exposes no update/delete). Action names are listed in the [audit-log spec](../feature-specs/audit-log.md).

## Consequences
- If the audit insert fails, the whole action fails (correct for compliance).
- Developers must remember to call `AuditService` in every use case; the audit spec's test matrix checks each action.
