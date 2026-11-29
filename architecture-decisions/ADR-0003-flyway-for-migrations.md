# ADR-0003: Flyway for database migrations

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** PROPOSED (owner required "migrations + seed data" but not the tool)

## Context
The owner requires FKs, indexes, constraints, timestamps, migrations and seed data. Spring Boot 4 auto-configures both Flyway and Liquibase, each through its own starter (`spring-boot-starter-flyway`, `spring-boot-starter-liquibase`) — source: Spring Boot 4.0 Migration Guide and https://docs.spring.io/spring-boot/how-to/data-initialization.html .

## Problem
Which migration tool gives a reliable schema with the least time and the most readable result?

## Options considered
1. **Hibernate `ddl-auto=update`** — zero effort; but no versioned history, cannot express partial unique indexes and CHECK constraints well, unsafe. Rejected.
2. **Liquibase** — database-agnostic changelogs (XML/YAML/SQL), rollback support, diff tooling. More concepts and verbosity; agnosticism not needed (PostgreSQL only).
3. **Flyway** — plain versioned SQL files (`V1__init.sql`), runs at startup, simple naming, PostgreSQL-specific features (partial indexes, `jsonb`, CHECKs) written directly. Needs `flyway-database-postgresql` module plus the Boot starter.

## Decision
**Flyway**, plain SQL migrations in `backend/src/main/resources/db/migration`. Hibernate `spring.jpa.hibernate.ddl-auto=validate`. Seed users are **not** in SQL migrations (passwords must not be committed); they come from the dev seeder ([ADR-0009](ADR-0009-seeded-staff-accounts.md)).

## Consequences
- The schema is reviewable SQL, which helps in the walkthrough (constraints that protect the lifecycle are visible).
- Migrations are append-only: never edit an applied migration; add `V2__…`. During the assessment, before anything is shared, editing `V1` and recreating the local DB (`docker compose down -v`) is acceptable and must be noted in the progress tracker.
- Integration tests run the same migrations against Testcontainers PostgreSQL.
