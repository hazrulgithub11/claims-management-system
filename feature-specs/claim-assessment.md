# Feature spec: Claim assessment

**Phase:** 2–3  
Covers information request/response, approve/reject, and settlement.

## Objective

Let officers (and managers where confirmed) progress a claim under review through info gathering to approval/rejection and settlement, always recording the actual decision maker.

## Business requirements

| Req | Status |
| --- | --- |
| Claimants provide additional information when asked | **CONFIRMED** brief |
| Staff review, assess, progress to settlement or rejection | **CONFIRMED** brief |
| Lifecycle: request info ↔ under review; approve; reject; settle | **CONFIRMED** owner |
| Always record actual decision maker | **CONFIRMED** |
| Do not assume manager can request info or settle | **CONFIRMED** owner → **MVP: officer-only** for request-info & settle |
| Manager may approve/reject **any** claim | **CONFIRMED** |

## User stories

1. As an officer, I request more information with a message.  
2. As a claimant, I respond to an open info request.  
3. As an officer (or manager), I approve or reject with a reason.  
4. As an officer, I record settlement amount and mark settled.

## Acceptance criteria

1. **Given** claim `UNDER_REVIEW` owned by officer, **When** request-information, **Then** status=`INFORMATION_REQUESTED`, request row open, audit written.  
2. **Given** `INFORMATION_REQUESTED` and open request, **When** owning claimant responds, **Then** status=`UNDER_REVIEW`, response stored, request closed.  
3. **Given** `UNDER_REVIEW`, **When** approve with reason, **Then** status=`APPROVED`, `ClaimDecision` with actor, audit.  
4. **Given** `UNDER_REVIEW`, **When** reject with reason, **Then** status=`REJECTED`, decision stored.  
5. **Given** `APPROVED`, **When** officer settles with amount, **Then** status=`SETTLED`, amounts on decision/claim updated consistently.  
6. **Given** manager, **When** approve/reject any claim in `UNDER_REVIEW` (even if assigned to someone else), **Then** success and `decided_by`=manager.  
7. **Given** invalid status, **When** any assessment action, **Then** 409.  
8. **Given** manager, **When** settle or request-info, **Then** 403 in MVP (**CONFIRMED** do-not-assume).

## Business rules

- Info request only from `UNDER_REVIEW` by active assignee officer.  
- Respond only by claim owner claimant; only when `INFORMATION_REQUESTED`.  
- Approve/reject from `UNDER_REVIEW` only (**PROPOSED:** not directly from `INFORMATION_REQUESTED` — force return path via response or officer cancel **OPEN** if cancel needed; MVP: require under review).  
- Settlement only from `APPROVED` by active assignee officer.  
- Reasons mandatory for approve/reject (**CONFIRMED** audit/reasons theme).  
- Settlement amount ≥ 0 (**PROPOSED**).

## API endpoints

### `POST /api/claims/{id}/request-information`

Auth: `OFFICER` (assignee)

Request: `{ "message": "string" }`  

Response `200`:

```json
{
  "success": true,
  "data": {
    "claimId": "uuid",
    "status": "INFORMATION_REQUESTED",
    "request": {
      "id": "uuid",
      "message": "string",
      "status": "OPEN",
      "requestedAt": "iso-8601"
    }
  }
}
```

### `POST /api/claims/{id}/respond-information`

Auth: `CLAIMANT` (owner)

Request: `{ "message": "string", "requestId": "uuid" }`  

`requestId` **PROPOSED** to target the open request.

Response `200`: status `UNDER_REVIEW` + response DTO.

### `POST /api/claims/{id}/approve`

Auth: `OFFICER` (assignee) | `MANAGER`

Request: `{ "reason": "string" }`  

Response `200`:

```json
{
  "success": true,
  "data": {
    "claimId": "uuid",
    "status": "APPROVED",
    "decision": {
      "id": "uuid",
      "decision": "APPROVED",
      "decisionReason": "string",
      "decidedBy": "uuid",
      "decidedAt": "iso-8601"
    }
  }
}
```

### `POST /api/claims/{id}/reject`

Auth: `OFFICER` (assignee) | `MANAGER`  

Request: `{ "reason": "string" }`  

Response `200`: status `REJECTED` + decision DTO (`decision: REJECTED`).

### `POST /api/claims/{id}/settle`

Auth: `OFFICER` (assignee)

Request: `{ "settlementAmount": 0.0, "note": "string" }`  

`note` **PROPOSED** optional.

Response `200`: status `SETTLED`; claim.settlementAmount set; decision updated or settlement decision row (**PROPOSED:** update/extend decision record + audit `CLAIM_SETTLED`).

## DB implications

- `claim_information_requests` / `claim_information_responses`  
- `claim_decisions`  
- Claim status transitions in same transaction as writes  
- Audit for each action  

## Authorization

| Action | Claimant | Officer | Manager |
| --- | --- | --- | --- |
| Request info | ✗ | assignee | ✗ MVP |
| Respond info | owner | ✗ | ✗ |
| Approve/reject | ✗ | assignee | any |
| Settle | ✗ | assignee | ✗ MVP |

## Edge cases

- Second info request while one OPEN → **PROPOSED** 409 or auto-close previous — choose 409 for simplicity  
- Settle amount missing → 400  
- Approve already rejected → 409  

## Tests

- Manager approves/rejects any (mandatory #5)  
- Invalid transitions rejected (mandatory #10)  
- Settlement recorded correctly (mandatory #12)  
- Audit records created (mandatory #11)
