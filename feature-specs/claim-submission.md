# Feature spec: Claim submission

**Phase:** 2–3  
**Related:** lifecycle in `architecture.md`

## Objective

Allow authenticated claimants to create motor or property claims and list/view only their own claims with status visibility.

## Business requirements

| Req | Status |
| --- | --- |
| Claimants report an incident and track their claim | **CONFIRMED** brief |
| Motor and property claim types | **CONFIRMED** brief/owner |
| Markets across six markets | **CONFIRMED** count; codes **OPEN** (proposed set in architecture) |
| Claim starts in `PENDING_ASSIGNMENT` | **CONFIRMED** owner lifecycle |
| Claimant sees own claims only | **CONFIRMED** |

## User stories

1. As a claimant, I submit a claim with type, market, incident date, description, and estimated loss.  
2. As a claimant, I see a list of my claims with status.  
3. As a claimant, I open a claim detail with timeline-oriented status.

## Acceptance criteria

1. **Given** a claimant JWT, **When** `POST /api/claims` with valid body, **Then** 201, status=`PENDING_ASSIGNMENT`, unique `claimReference`, audit `CLAIM_CREATED`.  
2. **Given** claimant A’s claims exist, **When** claimant B lists claims, **Then** B never sees A’s rows.  
3. **Given** claimant A, **When** A `GET /api/claims/{id}` for B’s id, **Then** 403 or 404 (**PROPOSED:** 404 to avoid leakage).  
4. **Given** officer/manager, **When** listing via claims API, **Then** behaviour follows role rules (officers: assigned + queue endpoints; managers: all — see assignment/management specs).  
5. **Given** invalid type or missing fields, **When** submit, **Then** 400.

## Business rules

- `claim_type` ∈ {`MOTOR`,`PROPERTY`} (**CONFIRMED** types; enum casing **PROPOSED** upper).  
- `market` ∈ configured six-market set.  
- `estimated_loss` ≥ 0 (**PROPOSED**).  
- `incident_date` not in the future (**PROPOSED**).  
- Initial `settlement_amount` null.  
- Server generates `claim_reference` (**PROPOSED** format `CLM-YYYYMMDD-XXXX`).

## API endpoints

### `POST /api/claims`

Auth: `CLAIMANT`  

Request:

```json
{
  "claimType": "MOTOR|PROPERTY",
  "market": "string",
  "incidentDate": "YYYY-MM-DD",
  "incidentDescription": "string",
  "estimatedLoss": 0.0
}
```

Response `201`:

```json
{
  "success": true,
  "data": {
    "id": "uuid",
    "claimReference": "string",
    "claimType": "MOTOR",
    "market": "SG",
    "status": "PENDING_ASSIGNMENT",
    "incidentDate": "YYYY-MM-DD",
    "incidentDescription": "string",
    "estimatedLoss": 0.0,
    "settlementAmount": null,
    "createdAt": "iso-8601",
    "updatedAt": "iso-8601"
  }
}
```

### `GET /api/claims`

Auth: authenticated  

Query (**PROPOSED**): `page`, `size`, `status`  

Behaviour:

- Claimant → only own  
- Officer → **PROPOSED:** own assigned active claims (queue is separate endpoint)  
- Manager → all claims  

Response `200`: `{ success, data: ClaimSummary[], meta }`

### `GET /api/claims/{id}`

Auth: authenticated + can-view rule  

Response `200`: claim detail DTO including current assignment summary and latest decision if any (**PROPOSED** composition).

## DB implications

- Insert `claims` row  
- Index `(claimant_id)`, `(status)`  
- Audit row  

## Authorization

| Action | Claimant | Officer | Manager |
| --- | --- | --- | --- |
| Create | own only | ✗ | ✗ |
| List | own | assigned (prop.) | all |
| Get by id | own | if assigned or in queue context | all |

## Edge cases

- Empty description → 400  
- Huge estimated loss → accept if within numeric column (**PROPOSED** Decimal 19,2)  
- Concurrent creates → unique reference retry (**PROPOSED**)

## Tests

- Claimant creates and lists own  
- Claimant cannot read other user’s claim (mandatory #1)  
- Created status is `PENDING_ASSIGNMENT`
