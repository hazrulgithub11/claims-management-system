# ADR-002: Spring Boot + PostgreSQL + Flyway

- **Status:** Accepted (stack **CONFIRMED**; Flyway **PROPOSED** choice among migration tools)
- **Date:** 2026-11-29

## Context

Brief allows C#/.NET or Java/Spring Boot. Owner confirmed Java/Spring Boot, Spring Data JPA, PostgreSQL, Maven. Migrations + seed required.

## Problem

Pick a migration tool and a concrete Boot version pin that is supportable and Java-21-compatible.

## Options

### Application framework

1. .NET — allowed by brief, not chosen by owner  
2. Spring Boot — **CONFIRMED**

### Version (verified 2026-11-29 via endoflife.date / Maven Central)

Spring Boot does **not** publish an official “LTS” label.

| Line | Latest checked | OSS support note |
| --- | --- | --- |
| 4.2 | 4.2.0 | Current newest |
| 4.1 | 4.1.3 | Maintained OSS |
| 3.5 | 3.5.16 | OSS ended 2026-06-30 |

### Migrations

1. **Flyway** — versioned SQL, strong Spring Boot integration  
2. **Liquibase** — XML/YAML/SQL, more flexible, heavier for MVP  
3. Hibernate `ddl-auto` only — unsafe for shared schema discipline

## Decision

- **Spring Boot 4.1.3** (**PROPOSED** pin) on **Java 21**, unless scaffolding proves a blocker — then document switch to 4.2.0.  
- **PostgreSQL 16** via Docker Compose (**PROPOSED**).  
- **Flyway** with SQL migrations under `classpath:db/migration`.

## Consequences

- **+** Idiomatic Spring path; easy local reproducibility  
- **+** Reviewable SQL in git (assessment-friendly)  
- **−** Must not enable destructive ddl-auto in committed config  
- Seed passwords live in migration/docs carefully (local only)
