# Feature spec: Auth and authorization

**Status labels:** **CONFIRMED** / **PROPOSED** / **OPEN**  
**Phase:** 1–2  
**Related ADR:** `architecture-decisions/003-jwt-bcrypt-rbac.md`

## Objective

Enable secure registration (claimants), login for all roles, and server-enforced RBAC + ownership so every subsequent feature can trust the identity on the request.

## Business requirements

| Req | Source |
| --- | --- |
| Claimants can register and login | **CONFIRMED** owner |
| Officers and managers login via seeded accounts (no staff admin UI) | **CONFIRMED** owner |
| Short-lived JWT access token only; BCrypt passwords; RBAC | **CONFIRMED** owner |
| Enforce authorization server-side | **CONFIRMED** brief/owner |

## User stories

1. As a **claimant**, I register with name/email/password so I can submit claims.  
2. As any **user**, I login and receive a token for API calls.  
3. As the **system**, I reject inactive users and wrong roles for protected routes.

## Acceptance criteria (Given / When / Then)

1. **Given** a new email, **When** `POST /api/auth/register` with valid payload, **Then** 201, role=`CLAIMANT`, password stored as BCrypt hash, no plaintext returned.  
2. **Given** valid credentials, **When** `POST /api/auth/login`, **Then** 200 with `accessToken`, `expiresIn`, and public user profile.  
3. **Given** a valid token, **When** `GET /api/auth/me`, **Then** 200 with current user.  
4. **Given** no/invalid token, **When** accessing protected API, **Then** 401.  
5. **Given** `CLAIMANT` token, **When** calling officer-only endpoint, **Then** 403.  
6. **Given** duplicate email on register, **When** submitted, **Then** 409 (or 400 with clear code) — **PROPOSED** 409.

## Business rules

- Only role assignable via register: `CLAIMANT` (**CONFIRMED** implication of seeded staff).  
- Staff roles created only in seed migration (**CONFIRMED**).  
- JWT contains at least `sub` (user id) and `role` (**PROPOSED**).  
- Token TTL from env `JWT_EXPIRATION_MS` (**PROPOSED**).

## API endpoints

### `POST /api/auth/register`

Auth: public  

Request:

```json
{ "name": "string", "email": "string", "password": "string" }
```

Response `201`:

```json
{
  "success": true,
  "data": {
    "id": "uuid",
    "name": "string",
    "email": "string",
    "role": "CLAIMANT"
  }
}
```

Errors: `400` validation, `409` email taken.

### `POST /api/auth/login`

Auth: public  

Request:

```json
{ "email": "string", "password": "string" }
```

Response `200`:

```json
{
  "success": true,
  "data": {
    "accessToken": "string",
    "expiresIn": 3600,
    "tokenType": "Bearer",
    "user": { "id": "uuid", "name": "string", "email": "string", "role": "CLAIMANT|OFFICER|MANAGER" }
  }
}
```

Errors: `401` bad credentials / inactive.

### `GET /api/auth/me`

Auth: Bearer any authenticated role  

Response `200`:

```json
{
  "success": true,
  "data": { "id": "uuid", "name": "string", "email": "string", "role": "string", "active": true }
}
```

## DB implications

- `users` table as in architecture ERD  
- Unique email  
- Seed: ≥1 officer, ≥1 manager, optional demo claimant (**PROPOSED**) — passwords defined in seed migration (documented in README, not real production secrets)

## Authorization matrix (baseline)

| Endpoint class | Claimant | Officer | Manager |
| --- | --- | --- | --- |
| Register/login | ✓ | ✓ login | ✓ login |
| Own claims | ✓ | — | — |
| Queue / assign | — | ✓ | ✓ as needed |
| Management reports | — | — | ✓ |

Detailed per-feature matrices in other specs.

## Edge cases

- Soft-disabled `active=false` user → login 401  
- Extremely long password → validation 400  
- Clock skew near JWT expiry → 401  

## Tests

- Register then login then `/me`  
- Duplicate email rejected  
- Officer token cannot hit manager-only route  
- Claimant cannot access another claimant’s claim (cross-feature; listed in mandatory suite #1)
