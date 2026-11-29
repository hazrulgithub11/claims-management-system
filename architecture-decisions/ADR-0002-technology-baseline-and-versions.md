# ADR-0002: Technology baseline and versions

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** Technology names CONFIRMED (owner). Exact versions PROPOSED (planning research).

## Context
The owner confirmed: Java, Spring Boot, Spring Security, JWT, BCrypt, Spring Data JPA/Hibernate, PostgreSQL, Maven; React, TypeScript, Vite, Tailwind, shadcn/ui, React Router, Axios, TanStack Query, React Context. Versions were not fixed. Planning originally assumed "Spring Boot 3.x / Spring Security 6 / React Router 7". Research on 2026-11-29 showed:
- Spring Boot 3.5 open-source support **ended 2026-06-30**; https://start.spring.io only offers 4.0.10, 4.1.3 and 4.2.0 (default 4.2.0). Sources: https://endoflife.date/spring-boot , https://github.com/spring-projects/spring-boot/releases
- Spring Boot 4.0 OSS support ends 2026-12-31; 4.1 → 2027-07-31; 4.2 (released 2026-11-19) → 2027-12-31.
- Boot 4.1.3 manages Spring Framework 7.0.11, Spring Security 7.1.3, Hibernate 7.4.15, Flyway 12.4.0, Jackson 3.1.8, Testcontainers 2.0.5, JUnit 6.0.3 (Maven Central BOM).
- React Router's current major is 8 (8.5.3); v7 is still maintained. React 19.3, Vite 8.4, Tailwind 4.3, TanStack Query 5.108 (npm registry, 2026-11-29).
- PostgreSQL 17 is supported until 2029-11; Flyway supports PostgreSQL 12–18 (PostgreSQL 19 came out 2026-11-19 and is too new).

## Problem
Which exact versions should the implementer scaffold so that everything is supported, compatible and well known to AI coding tools?

## Options considered
1. **Spring Boot 3.5.x** — most AI training examples use it; but out of OSS support and not on start.spring.io. Rejected.
2. **Spring Boot 4.2.0** — newest; 10 days old at time of writing, fewer patch fixes.
3. **Spring Boot 4.1.x** — current patch 4.1.3, supported to mid-2027, on start.spring.io, springdoc compatible.
4. Java 21 vs 25 — both LTS and supported by Boot 4.1. 21 is the most widely installed LTS and has the most examples.
5. React Router 7 vs 8 — v8 is current; the data-mode API (`createBrowserRouter`) used here exists in both.

## Decision
- **Java 21 LTS**, **Spring Boot 4.1.x** (start with 4.1.3; newer 4.1 patches allowed), Maven Wrapper.
- **PostgreSQL 17** (`postgres:17-alpine`).
- **Node 24 LTS**, **React 19**, **Vite 8**, TypeScript as installed by `create-vite`, **Tailwind 4** via `@tailwindcss/vite`, **shadcn/ui CLI** (`npx shadcn@latest`), **React Router 8 in data mode**, **TanStack Query 5**, **Axios 1**.
- Full table with official links: [architecture.md §1](../architecture.md#1-technology-stack-and-versions).
- Moving to Spring Boot 4.2.x is acceptable without a new ADR if a 4.1 problem appears; record it in the progress tracker and journal.

## Consequences
- The implementer must use Boot 4 idioms (modular starters, Jackson 3 `tools.jackson`, `@MockitoBean`, `spring-boot-starter-flyway`). These traps are listed in architecture.md §1.1. AI-generated Boot 3 snippets must be checked.
- Spring Security is **7.x**, not 6. The `SecurityFilterChain` lambda DSL is the same style; removed deprecated APIs (e.g. `and()`) must not be used.
- If TypeScript 7 (native compiler) causes tooling issues with any plugin, pin TypeScript to the latest 5.x/6.x that works and record it. (Not observed; just a fallback.)
