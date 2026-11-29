# Feature spec: Claim withdrawal

**Phase:** 2

## Objective

Allow a claimant to withdraw their own claim **only** while it awaits assignment, with a mandatory reason, leaving a terminal `WITHDRAWN` record (not a hard delete).

## Business requirements

| Req | Status |
| --- | --- |
| Withdraw with mandatory reason only when `PENDING_ASSIGNMENT` | **CONFIRMED** |
| Withdrawal by owner only | **CONFIRMED** |
| Terminal, not deleted | **CONFIRMED** |
| Released claims return to pending and can then be withdrawn | **CONFIRMED** |

## User stories

1. As a claimant, I withdraw an unassigned claim and explain why.  
2. As a claimant, I cannot withdraw once an officer has picked it up.

## Acceptance criteria

1. **Given** own claim `PENDING_ASSIGNMENT`, **When** withdraw with reason, **Then** 200, status=`WITHDRAWN`, audit with reason.  
2. **Given** claim `UNDER_REVIEW` (or later), **When** withdraw, **Then** 409.  
3. **Given** another user’s claim, **When** withdraw, **Then** 403/404.  
4. **Given** missing reason, **When** withdraw, **Then** 400.  
5. **Given** previously released claim now `PENDING_ASSIGNMENT`, **When** owner withdraws, **Then** success.

## Business rules

- Owner + `PENDING_ASSIGNMENT` + non-blank reason  
- No delete of claim, assignments history, or documents  
- Further mutations (assign/approve/…) on `WITHDRAWN` → 409  

## API endpoints

### `POST /api/claims/{id}/withdraw`

Auth: `CLAIMANT`

Request:

```json
{ "reason": "string" }
```

Response `200`:

```json
{
  "success": true,
  "data": {
    "id": "uuid",
    "status": "WITHDRAWN",
    "withdrawnReason": "string",
    "updatedAt": "iso-8601"
  }
}
```

**PROPOSED:** store reason on claim column `withdrawal_reason` and/or audit `details` (prefer both: column for display, audit for trail).

Errors: `400`, `403`/`404`, `409`.

## DB implications

- **PROPOSED** nullable `claims.withdrawal_reason`  
- Status update + audit in one transaction  

## Authorization

Claimant owner only.

## Edge cases

- Double withdraw → 409  
- Blank/whitespace reason → 400  

## Tests

- Customer withdraws pending (mandatory #8)  
- Can’t withdraw assigned (mandatory #9)
