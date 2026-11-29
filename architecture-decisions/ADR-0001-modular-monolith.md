# ADR-0001: Modular monolith organised by business module

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** CONFIRMED (owner). Reasoning written during planning.

## Context
The brief asks: "Is the backend one service or more than one? What drives that decision?" The time box is 2–3 hours (5 h cap). One developer, one database, local run only. The owner chose a modular monolith with modules: auth, users, claims, assignments, documents, decisions, management, audit.

## Problem
How should the backend be split so it is quick to build and run, but still shows clear domain boundaries?

## Options considered
1. **Microservices** (e.g. claims, assignment, documents, reporting services) — shows distribution skills; but needs service discovery, several databases or shared DB anti-pattern, distributed transactions for pickup + audit, and much more setup. Not achievable well in 5 hours.
2. **Layered monolith** (controller/service/repository folders) — fastest to start, but business boundaries are invisible and the code becomes tangled.
3. **Modular monolith** — one deployable, one database, packages by business module with explicit public services between modules.

## Decision
Option 3. One Spring Boot app; packages per module with `api / application / domain / infrastructure` sub-packages; modules call each other only through public application services. Rules are in [architecture.md §3](../architecture.md#3-backend-architecture-modular-monolith).

## Consequences
- One transaction can cover claim update + assignment + audit, which makes atomic pickup and reliable audit simple.
- One process to start locally; matches "working application that can be started locally".
- Boundaries are enforced by convention and review, not by the compiler. Optional later: Spring Modulith or ArchUnit tests to verify boundaries (not in MVP).
- Walkthrough line: "Same team, same data, same release cycle, tight consistency needs → one deployable. Modules are drawn where a service boundary would go if scale or team size ever required it (e.g. documents or reporting first)."
