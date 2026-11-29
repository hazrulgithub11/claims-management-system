# ADR-001: Modular monolith

- **Status:** Accepted (**CONFIRMED** owner direction)
- **Date:** 2026-11-29

## Context

The brief asks whether the backend is one service or more and what drives that decision. Assessment time is 2–3h (hard cap 5h).

## Problem

Choose service boundaries that are defensible in a walkthrough without burning the time budget on distributed systems.

## Options

1. **Microservices** (claims, users, assignments separate deployables + network)  
2. **Modular monolith** (one Spring Boot app, package-by-domain modules)  
3. **Single unstructured codebase** (no module boundaries)

## Decision

**Option 2 — Modular monolith** with modules: auth, users, claims, assignments, documents, decisions, management, audit.

## Consequences

- **+** One process to run locally; simple transactions for assign/decide/audit  
- **+** Clear seams if Kafka/services are introduced later  
- **−** Discipline required to avoid cross-module spaghetti  
- Matches owner confirmation; aligns with ruthless prioritisation in the brief
