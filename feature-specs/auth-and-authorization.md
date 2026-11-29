# Feature Spec: Authentication and Authorization

**Decisions:** [ADR-0004](../architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md), [ADR-0009](../architecture-decisions/ADR-0009-seeded-staff-accounts.md) · **Architecture:** [§6](../architecture.md#6-authentication-and-authorization) · **Tickets:** 004, 007, 008, 025, 026

## 1. Objective
Let claimants register and log in, let seeded staff log in, and make sure every API call is checked for identity, role and ownership on the server.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| AUTH-1 | Claimants can register an account and log in. | CONFIRMED (owner) |
| AUTH-2 | Officers and managers log in with pre-configured accounts; no self-registration for staff; no staff-management screens. | CONFIRMED (owner) |
| AUTH-3 | Passwords hashed with BCrypt. | CONFIRMED (owner) |
| AUTH-4 | JWT short-lived access token only (no refresh token). | CONFIRMED (owner) |
| AUTH-5 | Role-based access (CLAIMANT, OFFICER, MANAGER) enforced server-side, plus ownership rules. | CONFIRMED (owner) |
| AUTH-6 | Token lifetime 30 minutes (configurable). | PROPOSED |
| AUTH-7 | Password minimum 8 characters, max 72 bytes (BCrypt input limit). | PROPOSED |
| AUTH-8 | Email is case-insensitive and unique. | PROPOSED |

## 3. User stories
- As a **claimant**, I want to create an account so I can submit and track claims.
- As any **user**, I want to log in and land on the home page for my role.
- As a **staff member**, I want my account to exist already so I can start work.
- As the **business**, I want users to only see and do what their role and ownership allow.

## 4. Acceptance criteria
1. **Given** a new email, **when** `POST /api/auth/register` with valid name/email/password, **then** 201 with the user (role CLAIMANT) and no password in the response; an audit row `USER_REGISTERED` exists.
2. **Given** an email already registered (any case), **when** registering, **then** 409 `EMAIL_ALREADY_REGISTERED`.
3. **Given** a request body with a `role` field, **when** registering, **then** the role is ignored and the user is CLAIMANT.
4. **Given** valid credentials, **when** `POST /api/auth/login`, **then** 200 with `accessToken`, `tokenType: "Bearer"`, `expiresAt`, and `user`.
5. **Given** a wrong password, unknown email, or inactive user, **when** logging in, **then** 401 `INVALID_CREDENTIALS` with the same message for all three cases.
6. **Given** a valid token, **when** `GET /api/auth/me`, **then** 200 with the current user.
7. **Given** no token, an expired token, or a token with a bad signature, **when** calling any protected endpoint, **then** 401 ProblemDetail `UNAUTHENTICATED`.
8. **Given** a CLAIMANT token, **when** calling `/api/management/dashboard`, **then** 403 `FORBIDDEN`.
9. **Given** the `dev` profile and seed env vars, **when** the app starts twice, **then** each seeded staff account exists exactly once with the configured role.

## 5. Business rules
- Only CLAIMANT accounts can be created through the API. (CONFIRMED)
- Inactive users (`active=false`) cannot log in. (PROPOSED)
- Login failures are not distinguished (no user enumeration). (PROPOSED)
- Role is read from the token for authorization, and the user id (`sub`) for ownership. (PROPOSED)

## 6. API

### `POST /api/auth/register` — public
Request:
```json
{ "name": "Aisha Rahman", "email": "aisha@example.test", "password": "min-8-chars" }
```
Validation: `name` 1–100 chars, not blank; `email` valid format, ≤ 254 chars; `password` 8–72 chars.
Response `201` (`Location: /api/auth/me`):
```json
{ "id": 7, "name": "Aisha Rahman", "email": "aisha@example.test", "role": "CLAIMANT" }
```
Errors: 400 `VALIDATION_FAILED`, 409 `EMAIL_ALREADY_REGISTERED`.

### `POST /api/auth/login` — public
Request: `{ "email": "...", "password": "..." }`
Response `200`:
```json
{
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresAt": "2026-11-29T03:30:00Z",
  "user": { "id": 7, "name": "Aisha Rahman", "email": "aisha@example.test", "role": "CLAIMANT" }
}
```
Errors: 400 `VALIDATION_FAILED`, 401 `INVALID_CREDENTIALS`.

### `GET /api/auth/me` — any authenticated
Response `200`: `UserResponse` (as above). Errors: 401.

### JWT payload (PROPOSED)
`{ "iss": "claims-platform", "sub": "7", "email": "...", "name": "...", "roles": ["CLAIMANT"], "iat": …, "exp": … }`

## 7. Database implications
- `users` table ([architecture.md §5](../architecture.md#5-database-design)); `UNIQUE(email)`, email stored lower-case.
- Seeder inserts staff only if the email is absent.

## 8. Authorization
| Endpoint group | Rule |
|---|---|
| `/api/auth/register`, `/api/auth/login` | permitAll |
| `/api/auth/me` | authenticated |
| `/api/management/dashboard`, `/api/management/liability-exposure` | MANAGER |
| `/api/management/workload`, `/api/management/performance` | OFFICER, MANAGER (OQ-04) |
| `/api/assignments/**` | OFFICER, MANAGER |
| everything else under `/api/**` | authenticated, then method + ownership checks in services |

Frontend: `RequireRole` guard per layout; unknown/forbidden route → redirect to the user's home. This is UX only.

## 9. Edge cases
- Email with surrounding spaces or upper case → trimmed + lower-cased before checks.
- Password longer than 72 bytes → 400 (BCrypt would silently truncate).
- `APP_JWT_SECRET` shorter than 32 bytes → app fails fast at startup with a clear message.
- Token valid but user since deactivated → still accepted until expiry (known limitation, ADR-0004).
- Two simultaneous registrations with the same email → DB unique constraint → 409 (catch `DataIntegrityViolationException`).

## 10. Tests
- Unit: email normalisation; JWT encode/decode round-trip; roles → authorities mapping.
- Integration (MockMvc + Testcontainers): AC 1–9; each role hitting a forbidden endpoint group gets 403; no token → 401 ProblemDetail JSON.
- Frontend (manual or Vitest): login redirects by role; 401 from API clears session and shows login.

## 11. Open questions
None specific. Related: OQ-04 (officer access to team reports).
