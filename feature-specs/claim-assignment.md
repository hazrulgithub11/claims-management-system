# Feature spec: Claim assignment (pickup, release, reassign)

**Phase:** 2  
**Related ADR:** `architecture-decisions/004-atomic-assignment-locking.md`

## Objective

Provide a shared pending queue, **atomic** officer pickup so two officers never both succeed, officer release with reason, and manager reassignment — while preserving assignment history.

## Business requirements

| Req | Status |
| --- | --- |
| Shared queue of incoming work for officers | **CONFIRMED** brief/owner |
| Atomic assignment; two officers never both succeed | **CONFIRMED** |
| Officer processes only own assigned claims | **CONFIRMED** |
| Release own claim with mandatory reason → `PENDING_ASSIGNMENT`; keep history | **CONFIRMED** |
| Manager can reassign between officers | **CONFIRMED** |
| Released claim may later be withdrawn by claimant | **CONFIRMED** |

## User stories

1. As an officer, I view the shared `PENDING_ASSIGNMENT` queue.  
2. As an officer, I pick up a claim and it becomes mine under review.  
3. As an officer, I release a claim I own with a reason.  
4. As a manager, I reassign a claim from one officer to another.

## Acceptance criteria

1. **Given** claim in `PENDING_ASSIGNMENT`, **When** officer calls assign, **Then** 200, status=`UNDER_REVIEW`, active `ClaimAssignment` created, audit written.  
2. **Given** two officers assign the same claim concurrently, **When** both requests complete, **Then** exactly one `200` and one `409` (or equivalent failure); only one active assignment.  
3. **Given** officer A owns claim, **When** officer B tries approve/release/process, **Then** 403.  
4. **Given** officer A owns claim in `UNDER_REVIEW`, **When** A releases with reason, **Then** status=`PENDING_ASSIGNMENT`, assignment closed with `released_at` + reason, history retained.  
5. **Given** manager, **When** reassign to officer C, **Then** previous active assignment closed, new active assignment to C, status remains or becomes `UNDER_REVIEW` as appropriate (**PROPOSED:** always end in `UNDER_REVIEW` with C active).  
6. **Given** claim not `PENDING_ASSIGNMENT`, **When** pickup attempted, **Then** 409.

## Business rules

1. Queue visibility: all officers (and managers) (**CONFIRMED**).  
2. Pickup allowed only from `PENDING_ASSIGNMENT`.  
3. Atomicity via **conditional update** (chosen) — see ADR-004.  
4. Release: only active assignee; reason required; not allowed in terminal states.  
5. Reassign: manager only; target must be active `OFFICER`.  
6. Assignment history never deleted (**CONFIRMED**).

## API endpoints

### `GET /api/assignments/queue`

Auth: `OFFICER` | `MANAGER`  

Query: `page`, `size`  

Response `200`: list of claims with `status=PENDING_ASSIGNMENT` (summary DTOs).

### `POST /api/claims/{id}/assign`

Auth: `OFFICER` (manager may use reassign instead — **PROPOSED:** officers self-assign only)

Request: `{}` empty or omitted body  

Response `200`:

```json
{
  "success": true,
  "data": {
    "claimId": "uuid",
    "status": "UNDER_REVIEW",
    "assignment": {
      "id": "uuid",
      "officerId": "uuid",
      "assignedBy": "uuid",
      "assignedAt": "iso-8601",
      "assignmentStatus": "ACTIVE"
    }
  }
}
```

Errors: `409` already taken / wrong status, `404`, `403`.

### `POST /api/claims/{id}/release`

Auth: `OFFICER` (must be active assignee)

Request:

```json
{ "reason": "string (required)" }
```

Response `200`:

```json
{
  "success": true,
  "data": {
    "claimId": "uuid",
    "status": "PENDING_ASSIGNMENT",
    "releasedAssignmentId": "uuid"
  }
}
```

### `POST /api/claims/{id}/reassign`

Auth: `MANAGER`  

Request:

```json
{ "officerId": "uuid", "reason": "string" }
```

`reason` **PROPOSED** required for audit clarity.

Response `200`: new active assignment + claim status `UNDER_REVIEW`.

## DB implications

- `claim_assignments` history rows  
- `assignment_status`: `ACTIVE` | `RELEASED` | `REASSIGNED` (**PROPOSED**)  
- Conditional update on `claims.status` from `PENDING_ASSIGNMENT` → `UNDER_REVIEW` where id=?  
- Optional partial unique index on `(claim_id) WHERE assignment_status = 'ACTIVE'`

## Authorization

| Action | Claimant | Officer | Manager |
| --- | --- | --- | --- |
| View queue | ✗ | ✓ | ✓ |
| Assign (pickup) | ✗ | ✓ | ✗ (**PROPOSED**) |
| Release | ✗ | own only | ✗ (**PROPOSED**; use reassign) |
| Reassign | ✗ | ✗ | ✓ |

## Edge cases

- Release without reason → 400  
- Reassign to claimant user id → 400  
- Reassign when claim `SETTLED`/`REJECTED`/`WITHDRAWN` → 409  
- Double release → 409  

## Tests

- Officer sees queue (mandatory #3)  
- Two officers cannot claim same (mandatory #4)  
- Officer releases own with reason (mandatory #6)  
- Released → `PENDING_ASSIGNMENT` (mandatory #7)  
- Officer cannot process another’s claim (mandatory #2)
