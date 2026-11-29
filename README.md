# Claims Management Platform

A full-stack web application for submitting, assigning, assessing and settling motor and property insurance claims, with separate experiences for **Claimants**, **Claims Officers** and **Managers**.

> Built as a time-boxed take-home assessment for a Full-stack Developer role. It is a neutral demo product, is **not** an official product of any insurer, and uses no insurer branding or proprietary material. It is designed to run **locally only**.

## Contents

1. [Project Overview](#1-project-overview)
2. [Key Features](#2-key-features)
3. [Technology Stack](#3-technology-stack)
4. [System Architecture](#4-system-architecture)
5. [Project Structure](#5-project-structure)
6. [Database Design](#6-database-design)
7. [Business Workflow](#7-business-workflow)
8. [API Documentation](#8-api-documentation)
9. [Authentication and Authorization](#9-authentication-and-authorization)
10. [Prerequisites](#10-prerequisites)
11. [Environment Configuration](#11-environment-configuration)
12. [Installation and Setup](#12-installation-and-setup)
13. [Demo Accounts](#13-demo-accounts)
14. [Running Tests](#14-running-tests)
15. [Known Limitations and Scope](#15-known-limitations-and-scope)
16. [Assessment Context](#16-assessment-context)
17. [Information Requiring Confirmation](#17-information-requiring-confirmation)

---

## 1. Project Overview

**Problem.** Claims are handled through fragmented channels: claimants cannot see progress, staff work from inboxes and spreadsheets with no view of workload, and managers lack a current picture of outstanding claims and liability (taken from the assessment brief, see [project-overview.md](project-overview.md)).

**Objectives.** Give claimants a self-service channel to report and track claims; give officers a shared queue with safe (race-free) pickup and a structured assessment flow; give managers live workload, performance and liability reporting. All business rules are enforced on the server.

| Role | Responsibilities in the application |
|---|---|
| Claimant | Registers, submits claims, uploads documents, answers information requests, withdraws unassigned claims, sees decisions. |
| Claims Officer | Picks claims from the shared queue, requests information, approves/rejects, settles approved claims, releases claims. Sees team workload and performance (read-only). |
| Manager | Sees all claims, approves/rejects (override), reassigns claims between officers, sees dashboard, workload, performance and liability exposure. |

## 2. Key Features

All items below were verified in the controllers/services and in the frontend router. Role-guarded routes exist for every item.

**Claimant** (`/claimant/*`)
- **Account access:** self-registration (`/register`) and login. Claimant is the only role that can self-register.
- **Claim submission:** claim type (MOTOR/PROPERTY), market (from configured list; currency derived from market), incident date (not in future), description, estimated loss. Optional document uploads (PDF/JPEG/PNG, 10 MB, max 20 per claim).
- **Claim tracking:** own claims list with filters/sort/pagination, claim detail, role-masked timeline of events.
- **Additional information:** see the open information request and respond with a message and optionally link previously uploaded documents.
- **Decision visibility:** decision outcome, reason and approved amount are shown on the claim. The deciding person's identity is hidden from claimants (officers appear as "Claims officer").
- **Withdraw:** only while the claim is `PENDING_ASSIGNMENT`, with a mandatory reason.

**Claims Officer** (`/officer/*`)
- **Incoming claims:** shared queue of `PENDING_ASSIGNMENT` claims (oldest first, filter by type/market).
- **Assignment and release:** atomic pickup; release own `UNDER_REVIEW` claim back to the queue with a mandatory reason. Assignment history is kept.
- **Assessment:** view claim, documents (download only), information requests, assignment history, timeline.
- **Status progression:** request information (`UNDER_REVIEW` → `INFORMATION_REQUESTED`), approve (with settlement amount), reject (with reason).
- **Settlement:** mark an `APPROVED` claim as `SETTLED`.
- **Team view:** read-only workload and performance (`/officer/team`).

**Manager** (`/manager/*`)
- **Dashboard:** counts by status and type, open claims, oldest pending submission, per-currency exposure summary.
- **Claims:** search/filter all claims, view details, approve/reject any eligible claim (manager override), reassign claims between active officers (mandatory reason).
- **Team workload:** pending queue size and active claims per active officer.
- **Performance:** per-person and team metrics over an optional UTC date range.
- **Liability exposure:** per-currency totals with optional grouping by market or claim type. No currency conversion.

Managers cannot request information or settle claims (verified: `REQUEST_INFO` and `SETTLE` transitions are officer-only).

## 3. Technology Stack

| Area | Technology | Purpose |
|---|---|---|
| Backend language/runtime | Java 21 | Application code |
| Backend framework | Spring Boot 4.1.3 (Web MVC, Validation, Actuator) | REST API |
| Persistence | Spring Data JPA / Hibernate, PostgreSQL JDBC driver | ORM and DB access (`ddl-auto: validate`) |
| Database | PostgreSQL 17 (`postgres:17-alpine` via Docker Compose) | System of record |
| Migrations | Flyway (`spring-boot-starter-flyway`, `flyway-database-postgresql`) | Versioned schema |
| Security | Spring Security, OAuth2 Resource Server (HS256 JWT), BCrypt | Authentication and RBAC |
| API docs (dev only) | springdoc-openapi 3.2.1 | Swagger UI under `dev` profile |
| Backend build | Maven (Maven Wrapper `./mvnw`, Maven 3.10.2) | Build/test |
| Backend tests | JUnit via Spring Boot test starters, Spring Security Test, Testcontainers (PostgreSQL), Maven Surefire + Failsafe | Unit, slice and integration tests |
| Frontend language | TypeScript (`~7.0.2`) | Typed UI code |
| Frontend framework | React 19 | UI |
| Frontend tooling | Vite 8, `@vitejs/plugin-react`, Tailwind CSS 4, oxlint | Dev server, build, styling, lint |
| UI libraries | shadcn/ui components (Base UI), lucide-react, sonner | Components, icons, toasts |
| Routing/data | React Router 8 (data router), TanStack Query 5, Axios | Routing, server state, HTTP |
| Forms/validation | react-hook-form, zod | Client-side form validation |
| Infrastructure | Docker Compose (PostgreSQL only) | Local database |

Versions are taken from `backend/pom.xml`, `frontend/package.json` and `docker-compose.yml`. Rationale for choices: [architecture-decisions/](architecture-decisions/).

## 4. System Architecture

A single-page React app talks to one Spring Boot backend over REST/JSON. The backend is a **modular monolith** (see [ADR-0001](architecture-decisions/ADR-0001-modular-monolith.md)) backed by one PostgreSQL database and a local-disk folder for uploaded documents. There are no message brokers, caches or additional services ([ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md)).

```mermaid
flowchart LR
  subgraph Browser
    SPA["React SPA<br/>(Vite dev server :5173)"]
  end
  subgraph Backend["Spring Boot backend :8080"]
    SEC["Security filter chain<br/>JWT resource server, CORS"]
    CTRL["REST controllers (api)"]
    SVC["Application services<br/>(@PreAuthorize, @Transactional)"]
    DOM["Domain<br/>(state machine, entities)"]
    REPO["Repositories (JPA / SQL)"]
    STORE["LocalDiskDocumentStorage"]
  end
  DB[("PostgreSQL 17")]
  DISK[["Local upload dir<br/>APP_STORAGE_DIR"]]

  SPA -- "/api/* (Vite proxy in dev), Bearer JWT" --> SEC
  SEC --> CTRL --> SVC --> DOM
  SVC --> REPO --> DB
  SVC --> STORE --> DISK
```

**Frontend/backend communication.** In development the Vite server (port 5173) proxies `/api` to `http://localhost:8080` (`frontend/vite.config.ts`). Axios uses base URL `VITE_API_BASE_URL` or `/api`, attaches `Authorization: Bearer <token>`, and clears cached data on `401`. Backend CORS allows origins from `APP_CORS_ALLOWED_ORIGINS`. TanStack Query polls live views every 30 s and refetches on window focus (no WebSockets/SSE).

**Backend structure.** Feature modules under `com.claimsplatform`, each layered `api` (controllers + DTO records) → `application` (services) → `domain` (entities, rules) → `infrastructure` (repositories). Modules: `auth`, `users`, `claims`, `assignments`, `decisions`, `documents`, `audit`, `management`, `shared`. `ClaimLifecycleService` is the single entry point that changes claim state.

**Processing model.** All processing is synchronous within the HTTP request. No `@Async`/queue code is present. The audit record is written in the same database transaction as the business change (`AuditService` uses `Propagation.MANDATORY`). Concurrency safety relies on conditional `UPDATE` statements (pickup, withdraw, reassign), a partial unique index for one active assignment, and a JPA `@Version` on claims.

**Authentication and authorization** are described in [section 9](#9-authentication-and-authorization).

## 5. Project Structure

```text
.
├── backend/                         Spring Boot application (Maven)
│   ├── pom.xml, mvnw, mvnw.cmd
│   └── src/
│       ├── main/java/com/claimsplatform/
│       │   ├── auth/                register / login / me, JWT issuing, SecurityConfig
│       │   ├── users/               User entity, roles, StaffSeeder, officers list
│       │   ├── claims/              Claim entity, state machine (ClaimTransition), submission,
│       │   │                        information requests, timeline
│       │   ├── assignments/         shared queue, pickup, release, reassign, history
│       │   ├── decisions/           approve, reject, settle
│       │   ├── documents/           upload/list/download, validation, local disk storage
│       │   ├── audit/               append-only audit log
│       │   ├── management/          dashboard, workload, performance, liability exposure
│       │   └── shared/              error handling (RFC 9457), config, markets, pagination
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/V1__init_schema.sql
│       └── test/                    unit, slice and Testcontainers integration tests
├── frontend/                        React + TypeScript SPA (Vite)
│   └── src/
│       ├── app/                     router.tsx (role-guarded routes), providers
│       ├── features/                auth, claims, assignments, decisions, documents, management
│       ├── layouts/                 Claimant / Officer / Manager shells
│       ├── components/              shared UI and shadcn/ui primitives
│       └── lib/                     Axios client, query client, formatters
├── docker-compose.yml               PostgreSQL 17 service
├── .env.example                     Environment variable template
├── docs/demo-script.md              Guided walkthrough of all roles
├── architecture-decisions/          ADR-0001 … ADR-0012
├── feature-specs/                   Per-feature specifications
├── tickets/                         Implementation tickets
└── architecture.md, project-overview.md, code-standards.md,
    progress-tracker.md, ai-workflow-rules.md, AI-WORKING-JOURNAL.md
```

## 6. Database Design

PostgreSQL schema managed by Flyway (`V1__init_schema.sql`); Hibernate only validates it. Identity primary keys (`BIGINT GENERATED ALWAYS AS IDENTITY`), `TIMESTAMPTZ` timestamps (UTC), `NUMERIC(14,2)` money.

```mermaid
erDiagram
  USERS ||--o{ CLAIMS : "claimant_id"
  USERS ||--o{ CLAIMS : "current_officer_id"
  CLAIMS ||--o{ CLAIM_ASSIGNMENTS : has
  USERS ||--o{ CLAIM_ASSIGNMENTS : "officer_id / assigned_by"
  CLAIMS ||--o{ CLAIM_INFORMATION_REQUESTS : has
  CLAIMS ||--o{ CLAIM_DOCUMENTS : has
  CLAIM_INFORMATION_REQUESTS ||--o{ CLAIM_DOCUMENTS : "information_request_id"
  CLAIMS ||--o{ CLAIM_DECISIONS : has
  USERS ||--o{ AUDIT_LOG : "actor_id"

  USERS { bigint id PK; varchar email UK; varchar role; boolean active }
  CLAIMS { bigint id PK; varchar claim_reference UK; bigint claimant_id FK; bigint current_officer_id FK; varchar status; numeric estimated_loss; numeric settlement_amount; bigint version }
  CLAIM_ASSIGNMENTS { bigint id PK; bigint claim_id FK; bigint officer_id FK; varchar assignment_status }
  CLAIM_INFORMATION_REQUESTS { bigint id PK; bigint claim_id FK; varchar status }
  CLAIM_DOCUMENTS { bigint id PK; bigint claim_id FK; bigint information_request_id FK; varchar storage_path }
  CLAIM_DECISIONS { bigint id PK; bigint claim_id FK; varchar decision; bigint decided_by FK }
  AUDIT_LOG { bigint id PK; varchar entity_type; bigint entity_id; varchar action; jsonb details }
```

Note: `audit_log.entity_id` is a plain id (no FK); `claims.settled_by`, `claim_assignments.assigned_by`, `claim_information_requests.requested_by/responded_by`, `claim_documents.uploaded_by` and `claim_decisions.decided_by` are FKs to `users`.

**Notable constraints** (from the migration):
- `users.role` ∈ `CLAIMANT | OFFICER | MANAGER`; unique email (stored normalised).
- `claims.status` ∈ `PENDING_ASSIGNMENT, UNDER_REVIEW, INFORMATION_REQUESTED, APPROVED, REJECTED, SETTLED, WITHDRAWN`; `claim_type` ∈ `MOTOR | PROPERTY`.
- `PENDING_ASSIGNMENT` claims must have no officer; `UNDER_REVIEW`/`INFORMATION_REQUESTED`/`APPROVED` claims must have one.
- `estimated_loss >= 0`; `settlement_amount` null or `> 0`; an `APPROVED` decision requires an amount `> 0`.
- At most one `ACTIVE` assignment per claim and at most one `OPEN` information request per claim (partial unique indexes).
- Claim reference format `CLM-<year>-<6 digits>` from sequence `claim_reference_seq`.
- Audit log has no update/delete methods in its repository and is written in the business transaction.

**Migrations.** Run automatically by Flyway at backend startup (`spring.flyway.enabled=true`, `classpath:db/migration`). Only `V1__init_schema.sql` exists.

**Seed data.** Dev-profile `ApplicationRunner`s (see [section 13](#13-demo-accounts)); no seed SQL file.

## 7. Business Workflow

Transitions are defined in `ClaimTransition` and enforced server-side; anything else returns `409 INVALID_STATE_TRANSITION`. `WITHDRAWN`, `REJECTED` and `SETTLED` are terminal. Claims are never deleted.

```mermaid
flowchart TD
  S([Claimant submits]) --> P[PENDING_ASSIGNMENT]
  P -- "Claimant withdraws (reason)" --> W[WITHDRAWN]
  P -- "Officer pickup (atomic)" --> U[UNDER_REVIEW]
  U -- "Officer releases (reason)" --> P
  U -- "Officer requests info" --> I[INFORMATION_REQUESTED]
  I -- "Claimant responds" --> U
  U -- "Officer or Manager approves (amount)" --> A[APPROVED]
  I -- "Manager approves (override)" --> A
  U -- "Officer or Manager rejects (reason)" --> R[REJECTED]
  I -- "Manager rejects (override)" --> R
  A -- "Assigned officer settles" --> T[SETTLED]
  U -. "Manager reassigns (status unchanged)" .-> U
  I -. "Manager reassigns (status unchanged)" .-> I
```

| Step | Rules |
|---|---|
| Submit | Claimant only. Market must be in configured list; incident date not in the future; estimated loss > 0. Starts as `PENDING_ASSIGNMENT`. |
| Pickup | Officer only. Atomic conditional update; if two officers race, one gets `409 CLAIM_ALREADY_ASSIGNED`. |
| Release | Assigned officer only, from `UNDER_REVIEW` only (not `INFORMATION_REQUESTED`). Reason 5–1000 chars. Returns to queue. |
| Reassign | Manager only, from `UNDER_REVIEW` or `INFORMATION_REQUESTED`. Target must be an active officer different from the current one. Reason 5–1000 chars. Status unchanged. |
| Request info | Assigned officer, from `UNDER_REVIEW`. Message 5–2000 chars. One open request per claim. |
| Respond | Owning claimant, from `INFORMATION_REQUESTED`. Message 1–4000 chars, up to 20 own document IDs from the same claim. |
| Approve | Assigned officer (from `UNDER_REVIEW`) or manager (from `UNDER_REVIEW`/`INFORMATION_REQUESTED`). Settlement amount required (> 0); note optional. A manager decision from `INFORMATION_REQUESTED` closes the open request. |
| Reject | Same actors/states as approve. Reason 5–1000 chars required. Completes the active assignment. |
| Settle | Assigned officer only, from `APPROVED`. Optional note; settlement amount unchanged. Completes the active assignment. |
| Withdraw | Owning claimant, `PENDING_ASSIGNMENT` only. Reason 5–1000 chars. |
| Documents | Claimant uploads only, while `PENDING_ASSIGNMENT`, `UNDER_REVIEW` or `INFORMATION_REQUESTED` (else `409 DOCUMENTS_LOCKED`). |

Every transition writes an audit entry (12 actions: `USER_REGISTERED`, `CLAIM_SUBMITTED`, `DOCUMENT_UPLOADED`, `CLAIM_ASSIGNED`, `CLAIM_RELEASED`, `CLAIM_REASSIGNED`, `INFORMATION_REQUESTED`, `INFORMATION_PROVIDED`, `CLAIM_APPROVED`, `CLAIM_REJECTED`, `CLAIM_SETTLED`, `CLAIM_WITHDRAWN`).

## 8. API Documentation

Base path `/api`. JSON unless stated. Except where marked **Public**, every endpoint needs `Authorization: Bearer <accessToken>`. Roles: C = CLAIMANT, O = OFFICER, M = MANAGER. In dev profile, Swagger UI is available at `/swagger-ui.html` (raw spec `/v3/api-docs`).

**Errors** use RFC 9457 `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`, a `code` property and, for validation errors, `errors: [{field, message}]`. Codes seen in the code: `VALIDATION_FAILED` (400), `UNAUTHENTICATED`/`INVALID_CREDENTIALS` (401), `FORBIDDEN`/`CLAIM_NOT_ASSIGNED_TO_YOU` (403), `CLAIM_NOT_FOUND`/`DOCUMENT_NOT_FOUND`/`USER_NOT_FOUND` (404), `CLAIM_ALREADY_ASSIGNED`, `INVALID_STATE_TRANSITION`, `CONCURRENT_MODIFICATION`, `DOCUMENTS_LOCKED`, `DOCUMENT_LIMIT_REACHED`, `EMAIL_ALREADY_REGISTERED` (409), `FILE_TOO_LARGE` (413), `UNSUPPORTED_FILE_TYPE` (415), `INVALID_REASSIGNMENT_TARGET` (400), `INTERNAL_ERROR` (500). Money amounts are returned as 2-decimal strings; list endpoints return `{content, page, size, totalElements, totalPages}`.

### Auth

| Method & path | Purpose | Auth / role | Request | Response |
|---|---|---|---|---|
| `POST /api/auth/register` | Register a claimant | **Public** | `{name (1–100), email, password (≥8 chars, ≤72 bytes)}`; any `role` field is ignored | `201` `{id, name, email, role}`; `409` if email exists |
| `POST /api/auth/login` | Obtain access token | **Public** | `{email, password}` | `200` `{accessToken, tokenType:"Bearer", expiresAt, user}`; `401 INVALID_CREDENTIALS` |
| `GET /api/auth/me` | Current user | Any authenticated | – | `200` `{id, name, email, role}` |

### Configuration

| Method & path | Purpose | Auth / role | Response |
|---|---|---|---|
| `GET /api/config/markets` | Configured markets and currencies | Any authenticated | `[{code, currency}]` |

### Claims

| Method & path | Purpose | Auth / role | Request | Response |
|---|---|---|---|---|
| `POST /api/claims` | Submit a claim | C | `{claimType: MOTOR\|PROPERTY, market, incidentDate (YYYY-MM-DD), incidentDescription (10–4000), estimatedLoss (0.01–9999999999.99, ≤2 dp)}` | `201` claim detail + `Location` |
| `GET /api/claims` | List claims (role-scoped) | C: own; O: assigned to self; M: all | Query: `page` (0), `size` (20, max 100), `sort` (`createdAt\|updatedAt\|incidentDate\|estimatedLoss[,asc\|desc]`), `status` (repeatable), `type`, `market`, `q` (staff only), `officerId` (manager only), `scope` | `200` page of claim summaries |
| `GET /api/claims/{id}` | Claim detail | C: own (else 404); O: queue or own (else 403); M: any | – | `200` claim detail incl. `allowedActions`, `openInformationRequest`, `decision` |
| `POST /api/claims/{id}/withdraw` | Withdraw | C (owner) | `{reason (5–1000)}` | `200` claim detail |
| `GET /api/claims/{id}/timeline` | Role-masked event timeline | Same visibility as claim detail | – | `200` `[{id, action, createdAt, actor, summary, details}]` |
| `POST /api/claims/{id}/request-information` | Ask claimant for info | O (assigned) | `{message (5–2000)}` | `200` claim detail |
| `POST /api/claims/{id}/respond-information` | Answer open request | C (owner) | `{message (1–4000), documentIds?: [long] (≤20)}` | `200` claim detail |
| `GET /api/claims/{id}/information-requests` | List info requests | Same visibility as claim detail | – | `200` `[{id, requestMessage, requestedBy, requestedAt, responseMessage, respondedAt, status, documents}]` |

### Assignments

| Method & path | Purpose | Auth / role | Request | Response |
|---|---|---|---|---|
| `GET /api/assignments/queue` | Shared pending queue (oldest first) | O, M | Query: `page`, `size`, `type`, `market` | `200` page of summaries |
| `POST /api/claims/{id}/assign` | Atomic pickup | O | – | `200` claim detail; `409 CLAIM_ALREADY_ASSIGNED` |
| `POST /api/claims/{id}/release` | Release to queue | O (assigned) | `{reason (5–1000)}` | `200` claim detail |
| `POST /api/claims/{id}/reassign` | Reassign to another officer | M | `{officerId, reason (5–1000)}` | `200` claim detail |
| `GET /api/claims/{id}/assignments` | Assignment history (newest first) | O, M (subject to claim visibility) | – | `200` `[{id, officer, assignedBy, assignedAt, releasedAt, releaseReason, assignmentStatus}]` |
| `GET /api/users/officers` | Active officers with active claim count | M | – | `200` `[{id, name, email, activeClaims}]` |

### Decisions

| Method & path | Purpose | Auth / role | Request | Response |
|---|---|---|---|---|
| `POST /api/claims/{id}/approve` | Approve | O (assigned), M | `{settlementAmount (0.01–999999999999.99), note? (≤1000)}` | `200` claim detail |
| `POST /api/claims/{id}/reject` | Reject | O (assigned), M | `{reason (5–1000)}` | `200` claim detail |
| `POST /api/claims/{id}/settle` | Mark settled | O (assigned) | optional `{note? (≤1000)}` | `200` claim detail |

### Documents

| Method & path | Purpose | Auth / role | Request | Response |
|---|---|---|---|---|
| `POST /api/claims/{id}/documents` | Upload | C (owner) | `multipart/form-data`, part `file` (PDF/JPEG/PNG, ≤10 MB) | `201` `{id, fileName, fileType, sizeBytes, uploadedBy, uploadedAt, informationRequestId}` |
| `GET /api/claims/{id}/documents` | List | Same visibility as claim detail | – | `200` list of the above |
| `GET /api/claims/{id}/documents/{documentId}/content` | Download | Same visibility as claim detail | – | `200` file stream, `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff` |

### Management

| Method & path | Purpose | Auth / role | Request | Response |
|---|---|---|---|---|
| `GET /api/management/dashboard` | Status/type counts, open claims, oldest pending, exposure summary | M | – | `{generatedAt, countsByStatus, openClaims, oldestPendingSubmittedAt, countsByType, liabilitySummary}` |
| `GET /api/management/workload` | Queue size and per-officer active counts | O, M | – | `{generatedAt, pendingAssignment, officers:[{officerId, officerName, underReview, informationRequested, approvedAwaitingSettlement, totalActive}]}` |
| `GET /api/management/performance` | Per-person and team metrics | O, M | Query: `from`, `to` (`YYYY-MM-DD`, optional) | `{generatedAt, from, to, people:[{userId, name, role, processed, approvals, rejections, settled, releases, avgHandlingHours, avgTimeToDecisionHours}], team}` |
| `GET /api/management/liability-exposure` | Per-currency exposure | M | Query: `groupBy` (`none`\|`market`\|`claimType`, default `none`), `market`, `claimType` | `{generatedAt, totals:[{currency, openEstimatedExposure, approvedNotSettled, outstandingExposure, totalApprovedSettlement, totalSettled, openClaimCount, approvedNotSettledCount}], breakdown:[…]}` |

### Other

| Method & path | Auth | Notes |
|---|---|---|
| `GET /actuator/health` | Public | Only the `health` actuator endpoint is exposed; no details. |

**Examples**

```bash
# Login
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"<email>","password":"<password>"}'

# Submit a claim (market code must exist in APP_MARKETS)
curl -s -X POST http://localhost:8080/api/claims \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"claimType":"MOTOR","market":"XA","incidentDate":"2026-11-20",
       "incidentDescription":"Rear bumper damaged in a parking collision.","estimatedLoss":1850.00}'

# Approve (officer or manager)
curl -s -X POST http://localhost:8080/api/claims/1/approve \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"settlementAmount":1700.00,"note":"Verified against invoice."}'
```

## 9. Authentication and Authorization

- **Login.** `POST /api/auth/login` looks the user up by email, requires `active = true`, checks the BCrypt hash, and returns the same `INVALID_CREDENTIALS` error for unknown user, inactive user or bad password. Passwords longer than 72 UTF-8 bytes are rejected (BCrypt limit).
- **JWT.** HS256, signed with `APP_JWT_SECRET` (the app fails at startup if missing or under 32 UTF-8 bytes). Claims: `iss` (`claims-platform`), `sub` (user id), `email`, `name`, `roles` (single role), `iat`, `exp`. Lifetime `APP_JWT_TTL_MINUTES` (default 30). Validation checks signature, expiry and issuer. No refresh tokens, no revocation.
- **Token handling in the SPA.** The session (token and user) is stored in `sessionStorage`, sent as a Bearer header by Axios; a `401` response clears the cached data.
- **Password hashing.** `BCryptPasswordEncoder` with strength 10.
- **RBAC.** The `roles` claim is mapped to `ROLE_*` authorities. Layers: (1) URL rules in `SecurityConfig` for `/api/management/**` and `/api/assignments/**`, `/api/users/officers`, everything else authenticated; (2) `@PreAuthorize` on service methods (`@EnableMethodSecurity`); (3) ownership/assignment checks and the state machine inside services; (4) frontend `RequireRole` route guards (UX only).
- **Public endpoints.** `POST /api/auth/register`, `POST /api/auth/login`, `GET /actuator/health`, CORS preflight, and (dev profile only) OpenAPI/Swagger paths.
- **Other behaviour.** Stateless sessions, CSRF disabled (Bearer-token API), 401/403 returned as problem+json. A claimant requesting another claimant's claim gets 404; an officer requesting a claim that is neither in the queue nor assigned to them gets 403. Claimants see masked staff identity and no release/reassign events.

**Security considerations (as implemented).** Staff accounts cannot be created through the API. Uploads are validated by size, declared MIME type, extension and magic bytes, stored under generated names, and served as attachments with `nosniff`. There is no rate limiting, account lockout, password reset, MFA or HTTPS configuration in the repository, and the token lives in `sessionStorage`. The project is intended for local use only and makes no production-readiness claim.

## 10. Prerequisites

| Software | Version | Source |
|---|---|---|
| Java JDK | 21 | `pom.xml` (`java.version`) |
| Docker with Compose | Recent version (author's environment: Docker 29.x) | PostgreSQL container; also required by Testcontainers tests |
| Node.js + npm | 24 LTS (documented in project docs; no `engines` field) | Author environment: v24.15.0 |
| Maven | Not needed; use `./mvnw` (Maven 3.10.2) | `maven-wrapper.properties` |
| Bash-compatible shell | For the `source ../.env` step | See Windows note below |

Free ports: 5432 (or `POSTGRES_PORT`), 8080, 5173.

## 11. Environment Configuration

Copy `.env.example` to `.env` (git-ignored) at the repository root. The backend imports `../.env` when started from `backend/` (`spring.config.import: optional:file:../.env[.properties]`), and `docker-compose.yml` reads the same file.

| Variable | Purpose | Example |
|---|---|---|
| `POSTGRES_DB` | Database name (Compose) | `claims` |
| `POSTGRES_USER` | Database user (Compose) | `claims` |
| `POSTGRES_PASSWORD` | Database password (**required** by Compose) | `<choose-a-local-password>` |
| `POSTGRES_PORT` | Host port for PostgreSQL | `5432` |
| `SPRING_DATASOURCE_URL` | JDBC URL (must match host port) | `jdbc:postgresql://localhost:5432/claims` |
| `SPRING_DATASOURCE_USERNAME` | JDBC user | `claims` |
| `SPRING_DATASOURCE_PASSWORD` | JDBC password (same as `POSTGRES_PASSWORD`) | `<same-local-password>` |
| `SPRING_PROFILES_ACTIVE` | Set to `dev` to enable seeders and Swagger | `dev` |
| `SERVER_PORT` | Backend port | `8080` |
| `APP_JWT_SECRET` | HS256 signing secret, ≥ 32 bytes (**required**) | `<output of: openssl rand -base64 48>` |
| `APP_JWT_TTL_MINUTES` | Access token lifetime | `30` |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated allowed origins | `http://localhost:5173` |
| `APP_STORAGE_DIR` | Upload directory (relative to backend working dir) | `./data/uploads` |
| `APP_MARKETS` | `CODE:ISO3-currency` pairs, comma-separated | `XA:USD,XB:EUR` |
| `SEED_MANAGER_EMAIL` / `SEED_MANAGER_PASSWORD` | Seeded manager (skipped if password empty) | `manager@example.test` / `<password>` |
| `SEED_OFFICER1_EMAIL` / `SEED_OFFICER1_PASSWORD` | Seeded officer 1 | `officer1@example.test` / `<password>` |
| `SEED_OFFICER2_EMAIL` / `SEED_OFFICER2_PASSWORD` | Seeded officer 2 | `officer2@example.test` / `<password>` |
| `APP_SEED_DEMO_DATA` | Also seed a demo claimant and 6 sample claims | `false` |
| `SEED_DEMO_CLAIMANT_EMAIL` / `SEED_DEMO_CLAIMANT_PASSWORD` | Demo claimant | `claimant@example.test` / `<password>` |
| `VITE_API_BASE_URL` | Frontend API base (optional; default `/api`) | `/api` |

`APP_MARKETS` values in `.env.example` are placeholders; the repository does not define the real six markets.

## 12. Installation and Setup

```bash
# 1. Clone
git clone <repository-url> claims-management-system
cd claims-management-system

# 2. Configure environment
cp .env.example .env
# Edit .env: set POSTGRES_PASSWORD and SPRING_DATASOURCE_PASSWORD (same value),
# APP_JWT_SECRET (>= 32 bytes), and the SEED_*_PASSWORD values you want.
# If port 5432 is taken: set POSTGRES_PORT=5433 and SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/claims

# 3. Start PostgreSQL (database is created by the container)
docker compose up -d postgres --wait
docker compose ps                      # expect "healthy"

# 4-7. Backend: Flyway migrates the schema and dev seeders run on startup
cd backend
set -a; source ../.env; set +a
./mvnw spring-boot:run                 # http://localhost:8080

# 8. Frontend (new terminal)
cd frontend
npm install
npm run dev                            # http://localhost:5173 (proxies /api to :8080)
```

- Migrations and seeding are automatic at backend startup; there are no separate commands. Seeding requires `SPRING_PROFILES_ACTIVE=dev` (set in `.env.example`).
- Health check: `curl http://localhost:8080/actuator/health` → `{"status":"UP"}`.
- Reset the database: `docker compose down -v` (deletes the volume). Uploaded files remain in `backend/data/uploads` and should be removed manually if desired.
- Windows: `source ../.env` is Bash syntax. Use Git Bash/WSL, or set the variables in your shell before `mvnw.cmd spring-boot:run`. (Not verified on Windows.)
- A step-by-step guided demo is in [docs/demo-script.md](docs/demo-script.md).

## 13. Demo Accounts

There are **no hard-coded credentials** in the repository. Accounts are created at startup by dev-profile seeders from environment variables (`StaffSeeder`, `DemoDataSeeder`, [ADR-0009](architecture-decisions/ADR-0009-seeded-staff-accounts.md)). Seeding is idempotent and skips any account whose email or password is not configured.

| Role | Display name | Email variable | Password variable |
|---|---|---|---|
| Manager | Claims Manager | `SEED_MANAGER_EMAIL` | `SEED_MANAGER_PASSWORD` |
| Officer | Officer One | `SEED_OFFICER1_EMAIL` | `SEED_OFFICER1_PASSWORD` |
| Officer | Officer Two | `SEED_OFFICER2_EMAIL` | `SEED_OFFICER2_PASSWORD` |
| Claimant (only when `APP_SEED_DEMO_DATA=true`) | Demo Claimant | `SEED_DEMO_CLAIMANT_EMAIL` | `SEED_DEMO_CLAIMANT_PASSWORD` |

Default emails in `.env.example` use the reserved `example.test` domain; passwords are blank and must be chosen by you. Additional claimants can self-register at `/register`.

With `APP_SEED_DEMO_DATA=true` (and only if no claims exist yet) six sample claims are created through the real services: one each in `PENDING_ASSIGNMENT`, `UNDER_REVIEW`, `INFORMATION_REQUESTED`, `APPROVED`, `SETTLED`, and (only if a manager is seeded) `REJECTED`. Officer 1 must be seeded for all but the first.

## 14. Running Tests

```bash
# Backend: unit/slice tests (Surefire) and integration tests (Failsafe, *IT classes)
cd backend
./mvnw verify

# Frontend: type-check + production build, and lint
cd frontend
npm run build
npm run lint
```

- **Docker must be running**: integration tests start a PostgreSQL 17 container with Testcontainers. Test configuration is `backend/src/test/resources/application-test.yml`.
- **Backend coverage (by test classes present):** claim state machine (including invalid transitions), allowed-actions calculation, claim access control, submission validation, withdrawal, queue and concurrent pickup (two threads), release, reassignment and history, information request loop, approve/reject/settle including manager override, document validation/storage/management, audit trail (all 12 actions, same-transaction rollback, claimant masking), authentication endpoints and JWT/security configuration, dashboard/workload/performance/liability reports, schema constraints, dev seeders, error handling, and dev-only OpenAPI.
- **Frontend:** there is **no automated frontend test suite or test script**. `npm run build` (`tsc -b && vite build`) and `npm run lint` (oxlint) are the only checks.
- The project's tracker records 352 passing backend tests; this was not re-run while writing this README.

## 15. Known Limitations and Scope

**Not implemented (excluded per project docs, [project-overview.md §7](project-overview.md)):** Kafka/message broker (REST only, [ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md)); staff-management screens (staff come from seeding); public hosting; refresh tokens, password reset, email verification, MFA; email/SMS notifications; real payments (settled = status + recorded amount); currency conversion (amounts reported per currency); cloud storage and virus scanning (local disk, [ADR-0008](architecture-decisions/ADR-0008-local-disk-document-storage.md)); multiple teams (all active officers are one team); internationalisation; type-specific claim fields (vehicle/property details).

**Technical limitations (observed in code/config):**
- Documents are on the local filesystem of the backend, not in the database.
- No automated frontend tests; no CI configuration in the repository.
- Only one Flyway migration; Docker Compose provides PostgreSQL only (backend and frontend are not containerised).
- Live updates are 30-second polling, not push.
- No rate limiting or account lockout; JWT cannot be revoked before expiry.
- Release is not allowed from `INFORMATION_REQUESTED`; managers must reassign instead.
- Document upload is claimant-only (staff can view/download but not upload).
- Officers' claim list (`GET /api/claims`) shows only claims assigned to them; unassigned claims are reached via the queue.

**Assumptions** (labelled as defaults pending owner confirmation in [progress-tracker.md](progress-tracker.md#outstanding-decisions--open-questions), OQ-01 … OQ-14): e.g. managers may decide claims in `INFORMATION_REQUESTED`; settlement amount is set at approval; officers get read-only workload/performance; claimants cannot see staff names; exposure = open estimated loss + approved-not-settled amounts per currency.

**Potential future improvements (not implemented):** frontend and end-to-end tests, CI, containerising the app, notifications, refresh-token flow, object storage.

## 16. Assessment Context

This repository is a take-home assessment for a Full-stack Developer role. The brief emphasised decisions and their explanation, how much was built and how well, backend depth, and transparent use of AI tools, within a 2–3 hour target and 5 hour cap, and required the app to run locally (no public hosting). The AI-assisted workflow is recorded in [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md); design rationale is in [architecture.md](architecture.md) and the [ADRs](architecture-decisions/). This is an independent demo and not an official product of any company.

## 17. Information Requiring Confirmation

- **Repository URL** for the clone step (a GitHub path appears in `progress-tracker.md` but was not confirmed as the submission URL).
- **Node.js and Docker minimum versions:** only "24 LTS" from project docs; no `engines` field. Tested versions are those on the author's machine.
- **Windows setup:** not verified; the `source ../.env` step is Bash-specific.
- **Test counts:** 352 passing tests comes from the project's own tracker, not from a run during this documentation task.
- **Frontend `VITE_API_BASE_URL`:** it is listed in `.env.example` at the repository root, but Vite reads `.env` files from `frontend/` by default; the root value is probably not picked up. The default `/api` proxy works without it.
- **Real market list:** `APP_MARKETS` contains placeholder codes; the six actual markets were never specified.
- **Open questions OQ-01 … OQ-14** remain recorded as proposed defaults, not owner-confirmed.
- **Stale statement in `project-overview.md`:** its header still says "documentation and planning only. No application code exists yet", which contradicts the implemented state.
