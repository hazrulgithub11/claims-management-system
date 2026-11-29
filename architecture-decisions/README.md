# Architecture Decision Records

Lightweight ADRs. Each has: Status, Date, Context, Problem, Options considered, Decision, Consequences.

Rules (from [ai-workflow-rules.md](../ai-workflow-rules.md)):
- Never edit the Decision of an **Accepted** ADR silently. To change it, add a new ADR that says "Supersedes ADR-00xx" and set the old one to "Superseded by ADR-00yy".
- CONFIRMED decisions (brief or owner) can only be changed by the owner. Record the owner's instruction in the new ADR and in [AI-WORKING-JOURNAL.md](../AI-WORKING-JOURNAL.md).
- Next number: **ADR-0013**. Copy [TEMPLATE.md](TEMPLATE.md).

| ADR | Title | Status | Label |
|---|---|---|---|
| [0001](ADR-0001-modular-monolith.md) | Modular monolith | Accepted | CONFIRMED (owner) |
| [0002](ADR-0002-technology-baseline-and-versions.md) | Technology baseline and versions | Accepted | stack CONFIRMED; versions PROPOSED |
| [0003](ADR-0003-flyway-for-migrations.md) | Flyway for database migrations | Accepted | PROPOSED |
| [0004](ADR-0004-jwt-auth-with-resource-server.md) | JWT + BCrypt + RBAC with Spring Security resource server | Accepted | JWT/BCrypt/RBAC CONFIRMED; mechanism PROPOSED |
| [0005](ADR-0005-atomic-claim-assignment.md) | Atomic claim pickup with conditional UPDATE | Accepted | atomicity CONFIRMED; mechanism PROPOSED |
| [0006](ADR-0006-react-instead-of-angular.md) | React instead of Angular | Accepted | CONFIRMED (owner override of brief preference) |
| [0007](ADR-0007-rest-only-no-kafka.md) | REST only, no Kafka | Accepted | CONFIRMED (owner); reasoning PROPOSED |
| [0008](ADR-0008-local-disk-document-storage.md) | Local disk document storage | Accepted | PROPOSED |
| [0009](ADR-0009-seeded-staff-accounts.md) | Seeded staff, no staff admin | Accepted | CONFIRMED (owner); seeding mechanism PROPOSED |
| [0010](ADR-0010-dtos-and-problem-details.md) | DTOs + RFC 9457 ProblemDetail | Accepted | DTOs CONFIRMED; format PROPOSED |
| [0011](ADR-0011-claim-state-machine-in-domain.md) | Lifecycle transition table in the domain | Accepted | states CONFIRMED; implementation PROPOSED |
| [0012](ADR-0012-audit-log-same-transaction.md) | Audit log in the same transaction | Accepted | audit CONFIRMED; mechanism PROPOSED |
