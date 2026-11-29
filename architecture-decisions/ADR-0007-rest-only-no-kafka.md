# ADR-0007: REST only, no Kafka (event-driven parts deferred)

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** "No Kafka; critical claim operations synchronous; optional Spring `@Async` for non-critical notifications only": CONFIRMED (owner). Reasoning and the future event list: PROPOSED.

## Context
The brief prefers "REST/HTTP and Kafka. You decide what uses which, and you should be prepared to explain that decision." It also asks "What operations need to be synchronous? What can be event-driven?" and "How do you handle the async nature of claims processing across both tiers?" The owner decided: no Kafka.

## Problem
How do we answer the sync/async question honestly without running a broker in a 5-hour build?

## Options considered
1. **Kafka for state changes** (e.g. ClaimSubmitted → assignment service) — shows event-driven design; but adds a broker (plus KRaft config) to local setup, needs idempotent consumers, makes the UI eventually consistent, and complicates the core test cases (atomic pickup, audit). Large time cost for one deployable that does not need it.
2. **Kafka only for side effects** (notifications, reporting) — less risky, but there are no real consumers in scope; it would be infrastructure for show.
3. **REST only, with a clear "would become events" list and an in-process seam** — synchronous transactions for everything that changes a claim; optional `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` for notifications (https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html).

## Decision
**Option 3.**
- Synchronous (REST, one DB transaction): submit, pickup, release, reassign, request/respond info, approve, reject, settle, withdraw, audit write. Reason: the user needs an immediate definite answer (especially "did I get this claim?"), and these must be atomic with their audit entry.
- The "async nature" of claims (days between steps) is modelled as **persisted state**, not as open connections. The frontend refreshes with TanStack Query (`refetchOnWindowFocus` + 30 s `refetchInterval`).
- Optional, not in MVP: in-process Spring application events published after commit, handled `@Async`, for notifications.

What would become event-driven later (with Kafka and a transactional outbox table so events are never lost or sent for rolled-back changes):
| Event | Possible consumers |
|---|---|
| `ClaimSubmitted` | acknowledgement email/SMS, fraud/triage scoring, auto-routing by market |
| `ClaimAssigned` / `ClaimReleased` / `ClaimReassigned` | workload projections, SLA timers |
| `InformationRequested` / `InformationProvided` | claimant notifications, reminder timers |
| `DocumentUploaded` | virus scanning, OCR / document classification |
| `ClaimApproved` / `ClaimRejected` | claimant notification, finance/payment system |
| `ClaimSettled` | finance ledger, reporting warehouse |

## Consequences
- Local setup stays to PostgreSQL only; fewer moving parts to break in the demo.
- Explainable answer for the panel: "Kafka earns its place when there are independent consumers or services. In this scope there is one deployable and no external consumers, so a broker would add failure modes without benefit. I kept a seam (domain events after commit) and listed which events would move to Kafka with an outbox."
- Risk: the panel may score Kafka usage. Accepted by the owner.
