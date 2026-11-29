# ADR-006: REST only for MVP — no Kafka

- **Status:** Accepted (**CONFIRMED** owner for MVP; brief asked REST+Kafka with “you decide”)
- **Date:** 2026-11-29

## Context

Brief: “Communication: REST/HTTP and Kafka. You decide what uses which, and you should be prepared to explain that decision.”

Owner: No Kafka. Critical claim ops synchronous; optional Spring `@Async` for non-critical notifications only.

## Problem

Satisfy the brief’s expectation of a conscious REST vs event-driven split without operating a broker in a 5-hour local assessment.

## Options

1. **REST + Kafka now** for selected events (status changed, audit, notifications)  
2. **REST only now**, document future event candidates  
3. **Kafka for everything** — inappropriate for request/response UX

## Decision

**Option 2.** All client-visible claim operations are synchronous REST. No Kafka dependency in Compose/MVP.

### What would be event-driven later (honest backlog)

| Candidate event | Why later |
| --- | --- |
| `ClaimStatusChanged` | Fan-out email/SMS, push, manager boards across services |
| `ClaimAssigned` | Notify officer; update read models |
| `DocumentUploaded` | Virus scan / thumbnail workers |
| `AuditRecorded` | Central SIEM sink |
| Liability projection refresh | Heavy aggregate materialization |

Until then, the **async nature of claims processing** is modelled as **long-lived state** (`INFORMATION_REQUESTED`, queue wait) rather than message buses — users poll/refetch via TanStack Query.

## Consequences

- **+** Fewer moving parts; higher chance of a working local demo  
- **+** Clear answer to “what is sync vs async” in domain terms  
- **−** Not demonstrating Kafka ops skill in-repo — mitigated by this ADR in walkthrough  
- Optional `@Async` notification stubs only if time permits; must not affect assign/decide consistency
