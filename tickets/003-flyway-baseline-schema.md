# 003 — Flyway baseline schema

- **Phase:** 1
- **Labels:** `phase:1`, `area:backend`, `area:db`, `size:M`
- **Depends on:** [002](002-backend-scaffold-spring-boot-4-1-java-21-maven.md)
- **Spec / design:** [architecture.md](../architecture.md) §5; [architecture-decisions/ADR-0003-flyway-for-migrations.md](../architecture-decisions/ADR-0003-flyway-for-migrations.md); [code-standards.md](../code-standards.md) §2.8

## Goal
Create the full schema in one migration with all constraints that protect the lifecycle.

## Acceptance criteria
- [ ] `V1__init_schema.sql` creates `users, claims, claim_assignments, claim_documents, claim_information_requests, claim_decisions, audit_log` and `claim_reference_seq` exactly as in architecture.md §5 (columns, FKs, CHECKs, indexes).
- [ ] Partial unique indexes exist: one ACTIVE assignment per claim; one OPEN information request per claim.
- [ ] CHECKs tie status to `current_officer_id` presence.
- [ ] JPA entities for all tables map cleanly: app starts with `ddl-auto=validate`.
- [ ] Integration test inserts a second ACTIVE assignment for the same claim directly via JDBC and gets a constraint violation.

## Notes
- Constraint naming per code-standards §2.8.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
