# Feature spec: Reporting and liability exposure

**Phase:** 2–4  
**Note:** This file is the **single source** for metric definitions. Dashboard UI consumes these APIs.

## Objective

Expose DB-derived workload, performance, and liability exposure metrics for managers so they can see team load and outstanding financial exposure without fabricated numbers.

## Business requirements

| Req | Status |
| --- | --- |
| Managers lack liability exposure visibility today — platform must provide it | **CONFIRMED** brief |
| Workload: claims per officer, under review count, pending count | **CONFIRMED** |
| Performance: processed, approvals/rejections, processing time where data supports | **CONFIRMED** |
| Liability: total estimated exposure, total approved settlement, outstanding exposure | **CONFIRMED** |
| Distinguish estimated loss vs approved settlement; never fabricate | **CONFIRMED** |

## User stories

1. As a manager, I see how many claims each officer currently holds.  
2. As a manager, I see approval/rejection throughput.  
3. As a manager, I see estimated vs settlement liability figures.

## Acceptance criteria

1. **Given** seeded assignments, **When** `GET /api/management/workload`, **Then** per-officer active counts + global pending + under-review totals match DB.  
2. **Given** decisions exist, **When** `GET /api/management/performance`, **Then** processed/approved/rejected counts match; processing time only if both assign and decide timestamps exist.  
3. **Given** claims with estimated_loss and settlements, **When** `GET /api/management/liability-exposure`, **Then** formulas below apply; no hardcoded demo money.  
4. **Given** officer token, **When** any reporting endpoint, **Then** 403.

## Business rules — formulas (**PROPOSED** precise definitions)

### Workload

- `pendingCount` = claims with `PENDING_ASSIGNMENT`  
- `underReviewCount` = claims with `UNDER_REVIEW` (+ **PROPOSED** include `INFORMATION_REQUESTED` as “with officer” or report separately — **choose:** separate field `informationRequestedCount`)  
- Per officer: count of claims with **active** assignment to that officer

### Performance

- `processedCount` = decisions in period (approve+reject) — **PROPOSED** all-time MVP if no date filter  
- `approvalCount` / `rejectionCount` from `claim_decisions`  
- `avgProcessingHours` = average of `(decided_at - assigned_at)` for decided claims that have an assignment history row (**only where data supports**; null if none)

### Liability

- `totalEstimatedExposure` = `SUM(estimated_loss)` for claims in outstanding pipeline statuses: `PENDING_ASSIGNMENT`, `UNDER_REVIEW`, `INFORMATION_REQUESTED`, `APPROVED` (not yet settled)  
- `totalApprovedSettlement` = `SUM(settlement_amount)` for `SETTLED` claims (or sum of decision settlement amounts — **PROPOSED:** use `claims.settlement_amount` where status=`SETTLED`)  
- `outstandingExposure` = **PROPOSED:** `totalEstimatedExposure` for non-settled outstanding statuses (same as totalEstimatedExposure above); do **not** mix estimated and settlement into one naive sum without labeling

Never invent values when tables are empty — return zeros.

## API endpoints

### `GET /api/management/workload`

Auth: `MANAGER`

```json
{
  "success": true,
  "data": {
    "pendingCount": 0,
    "underReviewCount": 0,
    "informationRequestedCount": 0,
    "officers": [
      { "officerId": "uuid", "officerName": "string", "activeAssignedCount": 0 }
    ]
  }
}
```

### `GET /api/management/performance`

Auth: `MANAGER`

```json
{
  "success": true,
  "data": {
    "processedCount": 0,
    "approvalCount": 0,
    "rejectionCount": 0,
    "avgProcessingHours": null,
    "officers": [
      {
        "officerId": "uuid",
        "officerName": "string",
        "processedCount": 0,
        "approvalCount": 0,
        "rejectionCount": 0,
        "avgProcessingHours": null
      }
    ]
  }
}
```

### `GET /api/management/liability-exposure`

Auth: `MANAGER`

```json
{
  "success": true,
  "data": {
    "totalEstimatedExposure": 0.0,
    "totalApprovedSettlement": 0.0,
    "outstandingExposure": 0.0,
    "currencyNote": "Amounts stored as decimal in DB; display currency not converted in MVP"
  }
}
```

Currency conversion **OPEN**/out of scope.

## DB implications

- SQL aggregates; consider indexes on `status`, `assignment_status`, `decided_at`  
- No separate warehouse  

## Authorization

Manager only.

## Edge cases

- Officer with zero assignments still listed if active staff (**PROPOSED:** list all seeded officers)  
- Negative loss prevented at write time  

## Tests

- Fixture-based aggregate assertions  
- Empty DB → zeros  
- Officer forbidden
