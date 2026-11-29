# Feature spec: Management dashboard

**Phase:** 3–4  
Reporting metrics detail: `reporting-and-liability-exposure.md` (single source for formulas).

## Objective

Give managers a consolidated operational view: claim volumes by status, ability to open any claim, search/filter, reassign, and approve/reject — without staff-admin screens.

## Business requirements

| Req | Status |
| --- | --- |
| Managers need real-time picture of outstanding claims / exposure | **CONFIRMED** brief |
| Manager: all claims, workload, performance, liability, reassign, approve/reject any | **CONFIRMED** owner |
| No staff management screens | **CONFIRMED** |
| Frontend: summary, awaiting assignment, under review, approved/rejected, search/filter | **CONFIRMED** |

## User stories

1. As a manager, I open a dashboard showing counts by pipeline stage.  
2. As a manager, I filter/search claims and open details.  
3. As a manager, I reassign or decide on claims from this context (APIs owned by assignment/assessment specs).

## Acceptance criteria

1. **Given** manager JWT, **When** `GET /api/management/dashboard`, **Then** 200 with counts derived from DB (pending, under review, info requested, approved, rejected, settled, withdrawn).  
2. **Given** non-manager, **When** dashboard called, **Then** 403.  
3. **Given** manager, **When** UI lists claims with filters, **Then** data matches API list (reuse `GET /api/claims` with manager scope **or** dashboard-specific list — **PROPOSED:** reuse claims list + dashboard summary endpoint).  
4. **Given** empty database, **When** dashboard loads, **Then** zeros — never fabricated sample metrics (**CONFIRMED** reporting rule).

## Business rules

- Read models are aggregate queries only  
- Decision/reassign actions delegate to existing endpoints (no duplicate business logic)  
- Always show actual decision maker on detail views  

## API endpoints

### `GET /api/management/dashboard`

Auth: `MANAGER`

Response `200` (**PROPOSED** shape):

```json
{
  "success": true,
  "data": {
    "countsByStatus": {
      "PENDING_ASSIGNMENT": 0,
      "UNDER_REVIEW": 0,
      "INFORMATION_REQUESTED": 0,
      "APPROVED": 0,
      "REJECTED": 0,
      "SETTLED": 0,
      "WITHDRAWN": 0
    },
    "outstandingClaims": 0,
    "generatedAt": "iso-8601"
  }
}
```

`outstandingClaims` **PROPOSED** = sum of non-terminal active pipeline statuses (`PENDING_ASSIGNMENT` + `UNDER_REVIEW` + `INFORMATION_REQUESTED` + `APPROVED` awaiting settle).

Workload / performance / liability: see reporting spec endpoints.

## DB implications

- Indexed `claims.status` for count queries  
- No separate dashboard table in MVP  

## Authorization

Manager only for `/api/management/*`.

## Edge cases

- Large datasets → counts still via SQL `GROUP BY`, not loading all entities  
- Concurrent updates → counts are point-in-time; no realtime websocket in MVP (**PROPOSED**)

## Tests

- Manager 200; officer 403  
- Counts match inserted fixtures  
- UI empty state when zeros
