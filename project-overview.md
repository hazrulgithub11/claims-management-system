# Project Overview — Claims Management Platform

> **Status:** documentation and planning only. No application code exists yet.
> **Labels used in every document:**
> - **CONFIRMED** — stated in the original assessment brief or by the project owner.
> - **PROPOSED** — an implementation decision made during planning. It can be changed, but the change must be recorded in an ADR (see `architecture-decisions/`).
> - **OPEN QUESTION** — not answered by the brief or the owner. A default is given so work can continue; the default is PROPOSED until confirmed.

This file is the single source for **what** we are building and **why**. For **how**, see [architecture.md](architecture.md). For current progress, see [progress-tracker.md](progress-tracker.md).

---

## 1. Purpose

This repository is a time-boxed take-home assessment for a graduate full-stack developer role. The task is to build a claims management platform for an insurer that handles motor and property claims. (CONFIRMED)

The assessment judges:
- the decisions made and how well they are explained, (CONFIRMED)
- how much is built, and how well, within the time limit, (CONFIRMED)
- how AI tools are directed, challenged and overridden (recorded in [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md)). (CONFIRMED)

## 2. Original requirements (summary of the brief)

The brief is the authority on requirements. Where the owner's implementation spec conflicts with the brief, the brief wins unless the owner explicitly overrode it (see §8).

| # | Requirement | Source |
|---|---|---|
| R1 | Claimants can report an incident (submit a claim). | CONFIRMED (brief) |
| R2 | Claimants can track their claim. | CONFIRMED (brief) |
| R3 | Claimants can provide additional information when asked. | CONFIRMED (brief) |
| R4 | Claimants receive decisions. | CONFIRMED (brief) |
| R5 | Claims staff can pick up incoming claims. | CONFIRMED (brief) |
| R6 | Claims staff can review and assess claims. | CONFIRMED (brief) |
| R7 | Claims staff can progress claims to settlement or rejection. | CONFIRMED (brief) |
| R8 | Claims staff can see their team's workload and performance. | CONFIRMED (brief) |
| R9 | Managers need a real-time picture of outstanding claims and liability exposure. | CONFIRMED (brief, background) |
| R10 | Both user types use the same frontend application. | CONFIRMED (brief) |
| R11 | Claims cover motor and property, across six markets. | CONFIRMED (brief) — the six markets are not named (see OQ-05) |
| R12 | Backend first; the backend is where most time should go. A strong backend with a partial frontend beats a rushed attempt at both. | CONFIRMED (brief) |
| R13 | Deliverables: git repo with meaningful commit history; app that starts locally; AI working journal committed with the code; supporting docs as appropriate. | CONFIRMED (brief) |
| R14 | No public hosting. No use of the insurer's proprietary material or branding. | CONFIRMED (brief) |
| R15 | Time: 2–3 hours target, 5 hours hard cap. | CONFIRMED (brief) |
| R16 | Communication: REST/HTTP and Kafka preferred; "you decide what uses which" and must be able to explain it. | CONFIRMED (brief) — owner chose REST only, see [ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md) |

Questions the brief asks the candidate to consider (to be answered in the walkthrough; answers live in [architecture.md](architecture.md) §12):
core entities and relations; one service or many; what is synchronous vs event-driven; who defines the frontend/backend contract; how to handle the async nature of claims processing; what an officer needs to see; what the system must know about outstanding liability.

## 3. Business context (CONFIRMED, brief)

Today the process is fragmented. Claimants submit by phone or email and cannot see progress. Staff manage work from shared inboxes and spreadsheets, with no view of workload. Managers have no real-time picture of outstanding claims or liability exposure.

## 4. Roles

Three roles. (CONFIRMED, owner)

### 4.1 Claimant (CONFIRMED, owner)
- Registers an account and logs in.
- Submits motor and property claims.
- Uploads supporting documents.
- Sees **only their own** claims and their status.
- Responds to information requests.
- Withdraws a claim **only** while it is `PENDING_ASSIGNMENT`, with a mandatory reason.

### 4.2 Claims Officer (CONFIRMED, owner)
- Uses a pre-created (seeded) account. No self-registration.
- Sees the shared `PENDING_ASSIGNMENT` queue (all officers see the same queue).
- Picks up a claim from the queue. Pickup is atomic: if two officers try at once, only one succeeds.
- Processes **only** claims assigned to themselves: review documents, request information, review responses, approve or reject, record the settlement amount, mark settled.
- Releases their own claim back to the queue with a mandatory reason. Assignment history is kept, with actor and timestamp.
- Sees the team's workload and performance, read-only. The brief gives this to claims staff; the owner lists it under Manager. (Default for OPEN QUESTION OQ-04)

### 4.3 Manager (CONFIRMED, owner)
- Uses a seeded account.
- Sees all claims and their details.
- Approves or rejects **any** claim (override). The actual decision maker is always recorded.
- Reassigns claims between officers.
- Sees team workload, team performance and liability exposure.
- No staff-management screens; staff accounts come from seed data. (CONFIRMED, owner)
- Does **not** request information or settle claims, because neither the brief nor the owner gives managers those actions. (CONFIRMED, owner: "don't assume")

## 5. Core functionality and claim lifecycle

The lifecycle below is the single source of truth for states. (CONFIRMED, owner) The full transition table with actors and guards is in [architecture.md §7](architecture.md#7-claim-lifecycle).

```
PENDING_ASSIGNMENT --officer pickup--> UNDER_REVIEW
UNDER_REVIEW --officer requests info--> INFORMATION_REQUESTED
INFORMATION_REQUESTED --claimant responds--> UNDER_REVIEW
UNDER_REVIEW --approve--> APPROVED --settle--> SETTLED
UNDER_REVIEW --reject--> REJECTED
PENDING_ASSIGNMENT --claimant withdraws (reason)--> WITHDRAWN
UNDER_REVIEW --officer releases (reason)--> PENDING_ASSIGNMENT
```

`WITHDRAWN`, `REJECTED` and `SETTLED` are terminal. Claims are never deleted. (CONFIRMED, owner) The backend rejects every transition not in the table. (CONFIRMED, owner)

## 6. Main workflows

1. **Submit and track** — claimant registers, logs in, submits a claim with optional documents, sees it as `PENDING_ASSIGNMENT`, then follows status changes on the claim timeline.
2. **Pickup and assess** — officer opens the shared queue, picks up a claim, reviews it and its documents, then either requests information, approves (with settlement amount) or rejects (with reason).
3. **Information loop** — officer requests information; claimant sees the request, replies with text and optional documents; claim returns to `UNDER_REVIEW`.
4. **Settle** — after approval, the assigned officer marks the claim settled.
5. **Release / reassign** — officer releases a claim with a reason (back to queue), or a manager reassigns it to another officer.
6. **Withdraw** — claimant withdraws a claim that nobody has picked up yet, with a reason.
7. **Oversight** — manager views dashboard, workload, performance and liability exposure, and can approve/reject any claim.

Each workflow has a feature spec in [feature-specs/](feature-specs/).

## 7. Scope

### In scope for the MVP (CONFIRMED, owner)
Everything in §4–§6, the 12 mandatory backend tests (see [code-standards.md §8](code-standards.md#8-testing)), an audit trail, and a frontend with three role layouts.

### Out of scope (PROPOSED unless marked)
| Item | Reason |
|---|---|
| Kafka or any message broker | CONFIRMED (owner). See ADR-0007. |
| Staff management screens | CONFIRMED (owner). Staff are seeded. |
| Public hosting / deployment | CONFIRMED (brief). |
| Refresh tokens, password reset, email verification, MFA | PROPOSED. Short-lived access token only (CONFIRMED, owner); the rest does not fit the time box. |
| Email/SMS notifications | PROPOSED. Claimants see updates in the app. Optional `@Async` hook only. |
| Payments / real settlement transfer | PROPOSED. "Settled" is a status plus a recorded amount. |
| Currency conversion | PROPOSED. Amounts are reported per currency (see OQ-06). |
| Cloud file storage, virus scanning | PROPOSED. Local disk storage, see ADR-0008. |
| Multiple teams / team hierarchy | PROPOSED. All officers form one team (see OQ-09). |
| Internationalisation | PROPOSED. English only. |

## 8. Owner overrides of the brief (CONFIRMED, owner)

| Brief says | Owner decided | Record |
|---|---|---|
| Angular frontend (preferred) | React + TypeScript | [ADR-0006](architecture-decisions/ADR-0006-react-instead-of-angular.md) |
| REST/HTTP **and** Kafka (preferred; candidate decides what uses which) | REST only; critical operations synchronous; optional Spring `@Async` for non-critical notifications | [ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md) |

Both are "preferred" in the brief, not mandatory, and the brief says "no other technology constraints". They must be defended in the walkthrough.

## 9. Constraints

- Time: 2–3 h target, 5 h hard cap. MVP in 2–3 h, the rest for testing and polish. (CONFIRMED)
- Runs locally only. (CONFIRMED)
- Neutral, professional insurance UI with no insurer branding, logos or proprietary material. (CONFIRMED)
- Do not overengineer. (CONFIRMED, owner)
- All rules are enforced on the server, not only in the frontend. (CONFIRMED, owner)
- Reporting numbers come only from the database; never fabricate metrics. (CONFIRMED, owner)

## 10. Open questions

The list of open questions and their working defaults lives in one place: [progress-tracker.md § Outstanding decisions](progress-tracker.md#outstanding-decisions--open-questions). Feature specs refer to them by ID (OQ-xx).
