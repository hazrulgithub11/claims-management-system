# Feature Spec: Management Dashboard and Team Workload

**Architecture:** [§8.2](../architecture.md#82-endpoint-index) · **Related:** [reporting-and-liability-exposure.md](reporting-and-liability-exposure.md) · **Tickets:** 022, 031, 032

## 1. Objective
Give managers a real-time summary of outstanding claims and team workload, and let them find any claim quickly. Give officers a read-only view of team workload (OQ-04).

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| DSH-1 | Managers need a real-time picture of outstanding claims. | CONFIRMED (brief) |
| DSH-2 | Claims staff see their team's workload. | CONFIRMED (brief); officer access default in OQ-04 |
| DSH-3 | Manager summary: awaiting assignment, under review, approved/rejected, search/filter, reassign, approve/reject any. | CONFIRMED (owner) |
| DSH-4 | Workload: claims per officer, under-review count, pending count. | CONFIRMED (owner) |
| DSH-5 | All numbers come from the database; no invented metrics. | CONFIRMED (owner) |
| DSH-6 | "Real-time" = computed on each request + frontend refresh every 30 s. | PROPOSED |
| DSH-7 | "Ageing" of the queue: age of the oldest pending claim. | PROPOSED (derived only from `created_at`) |

## 3. User stories
- As a **manager**, I want counts of claims by status so I know where work is stuck.
- As a **manager**, I want to see how many claims each officer holds so I can rebalance.
- As an **officer**, I want to see the team's workload so I know how busy everyone is.

## 4. Acceptance criteria
1. **Given** claims in all statuses, **when** a manager calls `GET /api/management/dashboard`, **then** counts per status match the database exactly (including zero for empty statuses).
2. **Given** officers with assigned claims, **when** `GET /api/management/workload`, **then** each active officer appears (also with zero claims) with counts of UNDER_REVIEW, INFORMATION_REQUESTED, APPROVED-awaiting-settlement, and total active; plus team-level pending queue count.
3. **Given** an officer token, **when** calling workload, **then** 200 (read-only); **when** calling dashboard, **then** 403.
4. **Given** a claimant token, **when** calling any management endpoint, **then** 403.
5. **Given** no claims at all, **then** all counts are 0 and `oldestPendingSubmittedAt` is null.

## 5. Business rules
- "Active" for workload = assigned claims in `UNDER_REVIEW`, `INFORMATION_REQUESTED`, `APPROVED` (not yet settled).
- Counts use `current_officer_id` + `status`; no caching.
- Deactivated officers are excluded from the workload list but their claims are still counted in status totals.

## 6. API

### `GET /api/management/dashboard` — MANAGER
```json
{
  "generatedAt": "2026-11-29T00:30:00Z",
  "countsByStatus": { "PENDING_ASSIGNMENT": 4, "UNDER_REVIEW": 6, "INFORMATION_REQUESTED": 2, "APPROVED": 3, "REJECTED": 5, "SETTLED": 9, "WITHDRAWN": 1 },
  "openClaims": 15,
  "oldestPendingSubmittedAt": "2026-11-20T01:00:00Z",
  "countsByType": { "MOTOR": 18, "PROPERTY": 12 },
  "liabilitySummary": [ { "currency": "XXX", "outstandingExposure": "123400.00" } ]
}
```
`openClaims` = PENDING_ASSIGNMENT + UNDER_REVIEW + INFORMATION_REQUESTED + APPROVED. `liabilitySummary` re-uses the reporting query (definition in [reporting spec](reporting-and-liability-exposure.md)).

### `GET /api/management/workload` — MANAGER, OFFICER (read-only)
```json
{
  "generatedAt": "...",
  "pendingAssignment": 4,
  "officers": [
    { "officerId": 3, "officerName": "Officer One", "underReview": 3, "informationRequested": 1, "approvedAwaitingSettlement": 1, "totalActive": 5 }
  ]
}
```

Claim search for managers uses `GET /api/claims` with filters ([claim-submission spec](claim-submission.md)).

## 7. Database implications
Read-only aggregate queries (`GROUP BY status`, `GROUP BY current_officer_id, status`). Existing indexes `(status)` and `(current_officer_id, status)` cover them. Queries live in `management/infrastructure` (JPQL or native SQL returning DTO projections).

## 8. Authorization
Dashboard: MANAGER. Workload: MANAGER, OFFICER. Claimant: never.

## 9. Edge cases
- Status with zero claims must still appear in `countsByStatus` (fill from the enum).
- Large numbers: counts as `long`.

## 10. Tests
- Integration: seed a known set of claims (fixtures), assert every number exactly. Officer → workload 200, dashboard 403. Claimant → 403.

## 11. Open questions
OQ-04 (officer access), OQ-09 (teams).
