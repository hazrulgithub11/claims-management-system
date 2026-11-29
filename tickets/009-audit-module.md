# 009 — Audit module

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:audit`, `size:S`
- **Depends on:** [003](003-flyway-baseline-schema.md)
- **Spec / design:** [feature-specs/audit-log.md](../feature-specs/audit-log.md); [architecture-decisions/ADR-0012-audit-log-same-transaction.md](../architecture-decisions/ADR-0012-audit-log-same-transaction.md)

## Goal
Provide an append-only audit writer used by all use cases.

## Acceptance criteria
- [ ] `AuditLog` entity, `AuditLogRepository` (no update/delete methods), `AuditService.record(entityType, entityId, action, actor, details)` with `@Transactional(propagation = MANDATORY)` so it can only run inside the caller's transaction.
- [ ] `AuditAction` enum with all actions from audit-log spec §3.
- [ ] `details` stored as `jsonb` (Hibernate JSON mapping) from a `Map<String,Object>`.
- [ ] Unit/integration test: record inside a transaction → row present; caller rolls back → no row.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
