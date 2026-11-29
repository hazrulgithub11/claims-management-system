# 002 — Backend scaffold (Spring Boot 4.1, Java 21, Maven)

- **Phase:** 1
- **Labels:** `phase:1`, `area:backend`, `area:infra`, `size:M`
- **Depends on:** [001](001-repo-skeleton-and-docker-compose-postgresql.md)
- **Spec / design:** [architecture.md](../architecture.md) §1.1, §3; [architecture-decisions/ADR-0002-technology-baseline-and-versions.md](../architecture-decisions/ADR-0002-technology-baseline-and-versions.md)

## Goal
Generate the Spring Boot project and module package skeleton so the app starts against the local database.

## Acceptance criteria
- [ ] Project generated from start.spring.io (or equivalent) with Boot **4.1.x**, Java 21, Maven Wrapper, group `com.claimsplatform`, artifact `claims-backend`.
- [ ] Starters: `spring-boot-starter-webmvc`, `-data-jpa`, `-validation`, `-security`, `-security-oauth2-resource-server`, `-flyway` + `org.flywaydb:flyway-database-postgresql`, `org.postgresql:postgresql` (runtime), `-actuator` (health only). Test: `spring-boot-starter-webmvc-test`, `-security-test`, `-data-jpa-test`, Testcontainers PostgreSQL + JUnit Jupiter. No Lombok.
- [ ] Empty module packages exist: `auth, users, claims, assignments, documents, decisions, management, audit, shared` each with `api/application/domain/infrastructure` as needed.
- [ ] `application.yml` reads all settings from env placeholders (see `.env.example`); `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`; optional `spring.config.import=optional:file:../.env[.properties]` for local convenience.
- [ ] Typed `AppProperties` (`@ConfigurationProperties(prefix="app")`) for jwt, cors, storage, markets.
- [ ] `./mvnw spring-boot:run` starts (with an empty V1 placeholder or after 003) and `GET /actuator/health` returns UP.
- [ ] `AbstractIntegrationTest` base class with a Testcontainers PostgreSQL 17 container using `@ServiceConnection`; one context-loads test passes with `./mvnw verify`.

## Notes
- Boot 4 traps listed in architecture.md §1.1 (modular starters, Jackson 3, `@MockitoBean`).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
