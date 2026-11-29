# Feature Spec: Reporting — Team Performance and Liability Exposure

**Architecture:** [§8.2](../architecture.md#82-endpoint-index), [§12](../architecture.md#12-answers-to-the-briefs-design-questions-for-the-walkthrough) · **Tickets:** 023, 032

## 1. Objective
Show how the team is performing and how much money the insurer is exposed to on outstanding claims — using only data stored in the database.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| REP-1 | Claims staff see their team's performance. | CONFIRMED (brief); officer access default in OQ-04 |
| REP-2 | Managers need a real-time picture of liability exposure. | CONFIRMED (brief) |
| REP-3 | Performance: claims processed, approvals/rejections, processing time where data supports it. | CONFIRMED (owner) |
| REP-4 | Liability: total estimated exposure, total approved settlement, outstanding exposure. Distinguish estimated loss from approved settlement. | CONFIRMED (owner) |
| REP-5 | DB-derived only; never fabricate metrics. | CONFIRMED (owner) |
| REP-6 | Amounts are reported **per currency**; no currency conversion. | PROPOSED (OQ-06) |
| REP-7 | Exact formulas below. | PROPOSED (OQ-13 for processing time; OQ-14 for exposure formula) |

## 3. Definitions (PROPOSED — single source for these formulas)

| Metric | Formula |
|---|---|
| **Open estimated exposure** | `SUM(estimated_loss)` for claims in `PENDING_ASSIGNMENT`, `UNDER_REVIEW`, `INFORMATION_REQUESTED` (not yet decided) |
| **Approved, not yet settled** | `SUM(settlement_amount)` for claims in `APPROVED` |
| **Outstanding exposure** | Open estimated exposure + Approved, not yet settled |
| **Total approved settlement** | `SUM(settlement_amount)` for claims in `APPROVED` or `SETTLED` |
| **Total settled (paid)** | `SUM(settlement_amount)` for claims in `SETTLED` |
| Excluded | `REJECTED`, `WITHDRAWN` contribute 0 |
| **Processed (per decision maker)** | count of `claim_decisions` with `decided_by` = user in the period |
| **Approvals / rejections** | the same, split by `decision` |
| **Settled count** | count of claims with `settled_by` = user and `settled_at` in the period |
| **Avg. handling time** | average of `decided_at − first assigned_at` (first `claim_assignments.assigned_at` for that claim), in hours, over decisions in the period |
| **Avg. time to decision** | average of `decided_at − claims.created_at`, in hours |

Processing-time metrics are `null` when there are no decisions in the period (never 0 or a guess).

## 4. User stories
- As a **manager**, I want to know total outstanding exposure per currency, so I can report risk.
- As a **manager**, I want to see estimated vs approved amounts separately.
- As a **manager / officer**, I want to see each person's decisions and average handling time.

## 5. Acceptance criteria
1. **Given** a fixture of claims with known amounts in two currencies, **when** `GET /api/management/liability-exposure`, **then** every figure matches §3 exactly, grouped per currency.
2. **Given** a REJECTED or WITHDRAWN claim, **then** it contributes 0 to every exposure figure.
3. **Given** `groupBy=market` (or `claimType`), **then** the response includes a breakdown with the same formulas per group (still per currency).
4. **Given** decisions made by officers and a manager, **when** `GET /api/management/performance`, **then** each decision is counted for the actual decision maker (manager decisions under the manager).
5. **Given** `from`/`to` query params, **then** only decisions/settlements inside the range are counted.
6. **Given** no decisions in the range, **then** processing-time fields are `null`.
7. **Given** an officer token: performance → 200; liability-exposure → 403. Claimant → 403 for both.

## 6. API

### `GET /api/management/liability-exposure` — MANAGER
Query: `groupBy` = `none` (default) | `market` | `claimType`, optional filters `market` (market code) and `claimType` (`MOTOR` | `PROPERTY`).
```json
{
  "generatedAt": "2026-11-29T00:30:00Z",
  "totals": [
    { "currency": "XXX", "openEstimatedExposure": "52000.00", "approvedNotSettled": "11400.00",
      "outstandingExposure": "63400.00", "totalApprovedSettlement": "40400.00", "totalSettled": "29000.00",
      "openClaimCount": 9, "approvedNotSettledCount": 3 }
  ],
  "breakdown": [
    { "group": "MOTOR", "currency": "XXX", "openEstimatedExposure": "30000.00", "approvedNotSettled": "8000.00", "outstandingExposure": "38000.00", "totalApprovedSettlement": "20000.00", "totalSettled": "12000.00" }
  ]
}
```
`breakdown` is empty when `groupBy=none`. Money as strings with 2 decimals.

### `GET /api/management/performance` — MANAGER, OFFICER (read-only)
Query: `from`, `to` (ISO dates, inclusive, optional; default all time).
```json
{
  "generatedAt": "...",
  "from": null, "to": null,
  "people": [
    { "userId": 3, "name": "Officer One", "role": "OFFICER", "processed": 7, "approvals": 5, "rejections": 2,
      "settled": 4, "releases": 1, "avgHandlingHours": 26.5, "avgTimeToDecisionHours": 49.0 }
  ],
  "team": { "processed": 12, "approvals": 8, "rejections": 4, "settled": 6, "avgHandlingHours": 30.1, "avgTimeToDecisionHours": 55.2 }
}
```
`releases` = count of the user's assignments with status RELEASED in the period (from `released_at`).

## 7. Database implications
Read-only aggregates over `claims`, `claim_decisions`, `claim_assignments`. Use native SQL with `SUM … FILTER (WHERE …)` or `CASE`, `GROUP BY currency`. Use `BigDecimal`; never sum in floating point. No new tables.

## 8. Authorization
Liability: MANAGER only. Performance: MANAGER, OFFICER (OQ-04).

## 9. Edge cases
- Claim approved then settled: counted in total approved and total settled, not in outstanding.
- Mixed currencies must never be added together.
- `from` after `to` → 400.

## 10. Tests
Fixture-based integration tests asserting exact numbers for AC 1–7; unit test for the processing-time calculation with null handling.

## 11. Open questions
OQ-04, OQ-06, OQ-13 (processing time definition), OQ-14 (exposure formula, e.g. whether to include reserve estimates the brief does not mention — default: no).
