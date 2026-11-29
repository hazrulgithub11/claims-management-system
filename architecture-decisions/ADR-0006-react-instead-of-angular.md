# ADR-0006: React instead of the brief's preferred Angular

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** CONFIRMED (owner override). Trade-off analysis written during planning.

## Context
The brief says "Both user types access the same Angular application" and lists Angular as the **preferred** frontend ("it is the frontend framework across both platforms"). It also says "No other technology constraints … frontend architecture — all your decisions." The owner explicitly confirmed React + TypeScript + Vite + Tailwind + shadcn/ui + React Router + Axios + TanStack Query. The single-application requirement is kept: one React app with three role layouts.

## Problem
Use the employer's preferred framework, or the stack the candidate can deliver fastest and defend line by line?

## Options considered
1. **Angular** — matches the employer's stack; signals alignment. Risk: the owner is less fluent, so within 5 hours output and the ability to defend every line ("you sign off every line") would drop.
2. **React (owner's choice)** — owner's confirmed stack; mature ecosystem for this kind of dashboard (shadcn/ui, TanStack Query); faster delivery for the owner.

## Decision
**React**, as confirmed by the owner. Keep the brief's actual intent: one application for all user types, with role-based layouts.

## Consequences
- Possible deduction for not using the preferred framework. Mitigation: the brief weights the backend most ("a well-built backend with a partial frontend will outscore a rushed attempt at both"), and the backend follows the preferred Java/Spring Boot stack.
- How to defend in the walkthrough (suggested wording, owner to adapt):
  - "Angular was listed as preferred, not required, and the brief says frontend architecture is my decision."
  - "I chose the stack I can defend line by line under a 5-hour cap, because the brief says I sign off every line."
  - "The concepts map directly: components ↔ components, Angular services + HttpClient ↔ Axios + TanStack Query hooks, route guards ↔ `RequireRole`, RxJS polling ↔ query `refetchInterval`. The REST contract is framework-independent, so an Angular client could be built against the same API."
- Recorded in [AI-WORKING-JOURNAL.md](../AI-WORKING-JOURNAL.md) as an owner override.
