# Feature spec: Audit log

**Phase:** 2 (write path with every mutating feature); optional read API Phase 4

## Objective

Record who did what, when, and why on claim-related actions so decision makers and releases/withdrawals are attributable during walkthrough and tests.

## Business requirements

| Req | Status |
| --- | --- |
| Audit actor / timestamp / reasons | **CONFIRMED** owner mandatory rule #8 |
| Always record actual decision maker | **CONFIRMED** |
| AI/assessment defence: show traceability | **CONFIRMED** brief evaluation culture |

## User stories

1. As a reviewer (hiring panel / manager), I can see an audit trail for critical claim actions.  
2. As the system, I write audit rows in the same transaction as the business change.

## Acceptance criteria

1. **Given** any covered mutating action, **When** it succeeds, **Then** an `audit_logs` row exists with `actor_id`, `action`, `entity_type`, `entity_id`, `created_at`, and reason/details when applicable.  
2. **Given** action rolls back, **When** TX fails, **Then** no orphan audit row.  
3. **Given** manager approves someone else’s claim, **When** audited, **Then** actor is the manager, not the assignee.

## Business rules

### Minimum audited actions (**CONFIRMED** themes + **PROPOSED** action names)

| Action | When |
| --- | --- |
| `USER_REGISTERED` | claimant register |
| `CLAIM_CREATED` | submit |
| `CLAIM_ASSIGNED` | pickup |
| `CLAIM_RELEASED` | release (include reason) |
| `CLAIM_REASSIGNED` | manager reassign |
| `INFO_REQUESTED` | request information |
| `INFO_RESPONDED` | respond |
| `CLAIM_APPROVED` | approve |
| `CLAIM_REJECTED` | reject |
| `CLAIM_SETTLED` | settle |
| `CLAIM_WITHDRAWN` | withdraw |
| `DOCUMENT_UPLOADED` | upload |

### Read API

**PROPOSED** for MVP walkthrough:

`GET /api/claims/{id}/audit` — Auth: `MANAGER` or assignee officer or owning claimant (**PROPOSED:** manager + assignee + owner).

If time-constrained, DB inspection via tests may suffice — but prefer the endpoint for demo. Mark implemented in tracker when done.

## API endpoints

### `GET /api/claims/{id}/audit` (**PROPOSED**)

Response `200`:

```json
{
  "success": true,
  "data": [
    {
      "id": "uuid",
      "entityType": "CLAIM",
      "entityId": "uuid",
      "action": "CLAIM_ASSIGNED",
      "actorId": "uuid",
      "details": { "reason": "string" },
      "createdAt": "iso-8601"
    }
  ]
}
```

No public “edit audit” API.

## DB implications

- Append-only `audit_logs`  
- `details` JSON/JSONB for reasons and snapshots  
- Index `(entity_type, entity_id, created_at)`

## Authorization

Writes: internal service only. Reads: per proposed rules.

## Edge cases

- Actor deleted/deactivated → keep actor_id FK or set ON DELETE RESTRICT (**PROPOSED:** RESTRICT / retain user rows)  
- Large details payload → keep small (ids + reason strings)

## Tests

- Audit records created (mandatory #11) for assign, release, decide, withdraw, settle  
- Actor equals authenticated user
