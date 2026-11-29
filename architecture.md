# Architecture — Claims Management Platform

> **Status:** planned architecture. Nothing is built yet. Labels: **CONFIRMED** (brief or owner), **PROPOSED** (planning decision, change only via a new or superseding ADR), **OPEN QUESTION** (default given; see [progress-tracker.md](progress-tracker.md#outstanding-decisions--open-questions)).
>
> This file is the single source for: technology versions, module boundaries, database design, security model, the API index, the lifecycle transition table and the diagrams. Business requirements live in [project-overview.md](project-overview.md). Endpoint details (DTOs, status codes) live in the [feature specs](feature-specs/). Coding rules live in [code-standards.md](code-standards.md).

---

## 1. Technology stack and versions

Versions were checked against official sources on **2026-11-29**. "Pin" means: use this line; take the newest patch of that line when you scaffold.

### 1.1 Backend

| Component | Choice | Version (pin) | Label | Source |
|---|---|---|---|---|
| Language | Java (Eclipse Temurin) | **21 LTS** | Java CONFIRMED (owner); 21 PROPOSED | Adoptium LTS list: https://adoptium.net/temurin/releases/ — Spring Boot 4.1 supports Java 17–26 (https://endoflife.date/spring-boot) |
| Framework | Spring Boot | **4.1.x** (4.1.3 at time of writing) | Spring Boot CONFIRMED; 4.1 PROPOSED, see [ADR-0002](architecture-decisions/ADR-0002-technology-baseline-and-versions.md) | https://spring.io/projects/spring-boot , https://github.com/spring-projects/spring-boot/releases |
| Core | Spring Framework | 7.0.x (managed by Boot 4.1.3: 7.0.11) | PROPOSED | Boot 4.1.3 BOM: https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-dependencies/4.1.3/ |
| Security | Spring Security (+ OAuth2 Resource Server for JWT) | 7.1.x (managed: 7.1.3) | Spring Security CONFIRMED; resource-server approach PROPOSED ([ADR-0004](architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md)) | https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html |
| ORM | Spring Data JPA / Hibernate ORM | Hibernate 7.4.x (managed) | CONFIRMED | Boot BOM above |
| JSON | Jackson | **3.x** (managed: 3.1.8; packages `tools.jackson.*`, annotations still `com.fasterxml.jackson.annotation`) | PROPOSED (Boot 4 default) | https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide |
| Migrations | Flyway (`spring-boot-starter-flyway` + `flyway-database-postgresql`) | 12.4.x (managed) | PROPOSED ([ADR-0003](architecture-decisions/ADR-0003-flyway-for-migrations.md)) | https://documentation.red-gate.com/flyway |
| Database | PostgreSQL | **17** (Docker image `postgres:17-alpine`) | PostgreSQL CONFIRMED; 17 PROPOSED | https://www.postgresql.org/support/versioning/ ; Flyway supports PG 12–18: https://documentation.red-gate.com/flyway/getting-started-with-flyway/system-requirements/supported-databases-and-versions |
| JDBC driver | org.postgresql:postgresql | 42.7.x (managed) | PROPOSED | Boot BOM above |
| Build | Maven (via Maven Wrapper `./mvnw`) | Maven ≥ 3.6.3 (use 3.9.x) | CONFIRMED (Maven) | https://docs.spring.io/spring-boot/system-requirements.html |
| Validation | Jakarta Validation (`spring-boot-starter-validation`) | managed | PROPOSED | Boot docs |
| Tests | JUnit Jupiter 6, Mockito, AssertJ, Spring test starters, Testcontainers 2 (PostgreSQL) | managed (JUnit 6.0.x, Testcontainers 2.0.x) | PROPOSED | Boot BOM above; https://java.testcontainers.org/ |
| API docs (optional) | springdoc-openapi `springdoc-openapi-starter-webmvc-ui` | **3.1.x–3.2.x** for Boot 4.1 (3.2.1 at time of writing; springdoc compatibility matrix) | PROPOSED, optional (ticket 033) | https://springdoc.org/ (FAQ: compatibility matrix) |

**Spring Boot 4 traps the implementer must know** (source: Spring Boot 4.0 Migration Guide, link above):
- Starters are modular. Use `spring-boot-starter-webmvc` (web), `spring-boot-starter-flyway` (Flyway no longer works with only the third-party jar), `spring-boot-starter-security-oauth2-resource-server`, and the matching `*-test` starters (e.g. `spring-boot-starter-webmvc-test`, `spring-boot-starter-security-test`, `spring-boot-starter-data-jpa-test`). `@WithMockUser` needs `spring-boot-starter-security-test`.
- Jackson 3: package `tools.jackson.databind`, not `com.fasterxml.jackson.databind`. To customise, define a `JsonMapper` bean, not `ObjectMapper`.
- `@MockBean` is gone; use `@MockitoBean`.
- `RestTemplate`/`TestRestTemplate` are deprecated in Boot 4.2; use `RestClient` / `RestTestClient` or `MockMvc` (`MockMvcTester`) in tests.
- Spring Boot **3.x is not an option**: 3.5 OSS support ended 2026-06-30 and start.spring.io only offers 4.0/4.1/4.2 (checked 2026-11-29).

### 1.2 Frontend

| Component | Choice | Version (pin) | Label | Source |
|---|---|---|---|---|
| Runtime | Node.js | **24 LTS** (React Router 8 needs ≥ 22.22) | PROPOSED | https://nodejs.org/en/about/previous-releases |
| Framework | React | **19.x** (19.3 at time of writing) | CONFIRMED (React); 19 PROPOSED | https://react.dev/versions |
| Language | TypeScript | the version `create-vite` installs (~7.0) | CONFIRMED (TS) | https://www.typescriptlang.org/ |
| Build | Vite (`npm create vite@latest` → React + TypeScript template) | **8.x** | CONFIRMED (Vite) | https://vite.dev/guide/ |
| Styling | Tailwind CSS v4 via `@tailwindcss/vite` plugin, `@import "tailwindcss";` in CSS, no `tailwind.config.js` needed | **4.x** | CONFIRMED (Tailwind) | https://tailwindcss.com/docs/installation/using-vite |
| UI components | shadcn/ui, installed with the CLI: `npx shadcn@latest init` (existing Vite project) then `npx shadcn@latest add <component>`; requires the `@/*` path alias in `tsconfig.json`, `tsconfig.app.json` and `vite.config.ts` | CLI 4.x | CONFIRMED (shadcn/ui) | https://ui.shadcn.com/docs/installation/vite , https://ui.shadcn.com/docs/tailwind-v4 |
| Toasts | `sonner` (shadcn deprecated its `toast` component in favour of `sonner`) | 2.x | PROPOSED | https://ui.shadcn.com/docs/components/sonner |
| Routing | React Router, **Data mode** (`createBrowserRouter` + `RouterProvider`), package `react-router` | **8.x** (8.5 at time of writing; v7 still maintained) | React Router CONFIRMED; v8 + data mode PROPOSED | https://reactrouter.com/start/modes |
| HTTP | Axios | 1.x | CONFIRMED | https://axios-http.com/docs/intro |
| Server state | TanStack Query (`@tanstack/react-query`) | **v5** | CONFIRMED | https://tanstack.com/query/v5/docs/framework/react/overview |
| Auth state | React Context | — | CONFIRMED | https://react.dev/reference/react/createContext |
| Forms | react-hook-form + zod (+ `@hookform/resolvers`) as used by shadcn form examples | latest | PROPOSED | https://ui.shadcn.com/docs/forms/react-hook-form |
| Global state | **No Redux** | — | CONFIRMED | — |
| Tests (optional) | Vitest + Testing Library | latest | PROPOSED, optional | https://vitest.dev/ |

Compatibility notes (checked on npm 2026-11-29): `react-router@8` peer-depends on `react >= 19.2.7`; `@tanstack/react-query@5` supports React 18 and 19; Vite 8 needs Node `^20.19 || >=22.12`; shadcn CLI needs Node ≥ 20.18.1. Node 24 LTS satisfies all of them.

### 1.3 Local infrastructure (PROPOSED)
- `docker-compose.yml` at repo root with one `postgres:17-alpine` service, a named volume, and a healthcheck. (Planned in ticket 001; not created yet.)
- Backend and frontend run on the host (`./mvnw spring-boot:run`, `npm run dev`). Running them in containers is optional.

## 2. Repository layout (PROPOSED)

```text
claims-management-system/
├── README.md, project-overview.md, architecture.md, ai-workflow-rules.md,
│   code-standards.md, progress-tracker.md, AI-WORKING-JOURNAL.md, .env.example
├── architecture-decisions/   ADR-0001 … (decision records)
├── feature-specs/            one spec per feature
├── tickets/                  implementation tickets + issues.json
├── docker-compose.yml        (ticket 001)
├── backend/                  Spring Boot app, Maven (ticket 002)
└── frontend/                 React app, Vite (ticket 006)
```

## 3. Backend architecture: modular monolith

One deployable Spring Boot application, split into **business modules** by package. (CONFIRMED, owner; reasoning in [ADR-0001](architecture-decisions/ADR-0001-modular-monolith.md))

Base package (PROPOSED): `com.claimsplatform`.

| Module (package) | Owns | Talks to |
|---|---|---|
| `auth` | register, login, JWT issue, `/api/auth/*`, security config | `users`, `audit` |
| `users` | `User` entity, roles, officer lookup, seeding | — |
| `claims` | `Claim` aggregate, lifecycle state machine, submission, listing, withdrawal, information requests/responses, timeline | `users`, `audit` |
| `assignments` | `ClaimAssignment`, queue, atomic pickup, release, reassign | `claims`, `users`, `audit` |
| `documents` | `ClaimDocument`, upload/list/download, local file storage | `claims`, `audit` |
| `decisions` | `ClaimDecision`, approve, reject, settle | `claims`, `audit` |
| `management` | read-only reporting queries (dashboard, workload, performance, liability) | reads DB via its own query repository |
| `audit` | `AuditLog`, append-only writer, read for timeline | — |
| `shared` | error handling (ProblemDetail), pagination DTO, clock, current-user helper, market/currency config (`GET /api/config/markets`) | — |

Placement of information requests inside `claims`: the owner's module list has no separate module for it, and it is part of the claim's lifecycle. (PROPOSED)

### 3.1 Inside each module (PROPOSED)

```text
com.claimsplatform.<module>/
├── api/             @RestController classes + request/response DTOs (records)
├── application/     @Service use cases, transactions, authorization checks
├── domain/          JPA entities, enums, domain rules (no Spring web imports)
└── infrastructure/  Spring Data repositories, file storage, external adapters
```

### 3.2 Boundary rules (PROPOSED)
1. A module may call another module **only** through that module's public `application` service (e.g. `ClaimLifecycleService`). Never use another module's repository or entity setters directly.
2. Controllers never return entities. DTOs only. ([ADR-0010](architecture-decisions/ADR-0010-dtos-and-problem-details.md))
3. All state changes to a claim go through `ClaimLifecycleService` in `claims`, which checks the transition table (§7). ([ADR-0011](architecture-decisions/ADR-0011-claim-state-machine-in-domain.md))
4. Audit entries are written in the **same transaction** as the change they describe. ([ADR-0012](architecture-decisions/ADR-0012-audit-log-same-transaction.md))
5. `management` is read-only and may use native/JPQL aggregate queries across tables. This is the one allowed cross-module read, because reporting is a read model.

### 3.3 Module map

```mermaid
flowchart LR
  subgraph Web["REST API (/api)"]
    AC[auth API]
    CC[claims API]
    ASC[assignments API]
    DC[documents API]
    DEC[decisions API]
    MC[management API]
  end
  AC --> AUTH[auth]
  CC --> CLAIMS[claims]
  ASC --> ASSIGN[assignments]
  DC --> DOCS[documents]
  DEC --> DECIS[decisions]
  MC --> MGMT[management]
  AUTH --> USERS[users]
  ASSIGN --> CLAIMS
  DOCS --> CLAIMS
  DECIS --> CLAIMS
  CLAIMS --> USERS
  ASSIGN --> USERS
  AUTH --> AUDIT[audit]
  CLAIMS --> AUDIT
  ASSIGN --> AUDIT
  DOCS --> AUDIT
  DECIS --> AUDIT
  MGMT -. read-only queries .-> DB[(PostgreSQL)]
  USERS --> DB
  CLAIMS --> DB
  ASSIGN --> DB
  DOCS --> DB
  DOCS --> FS[(Local disk: uploads)]
  DECIS --> DB
  AUDIT --> DB
```

## 4. Frontend architecture

One React app with three role layouts. (CONFIRMED, owner)

```text
frontend/src/
├── app/router.tsx          createBrowserRouter; role-guarded route trees
├── app/providers.tsx       QueryClientProvider, AuthProvider, Toaster
├── features/auth/          AuthContext, login/register pages, RequireRole guard
├── features/claims/        claim list, detail, submit form, timeline, withdraw, info response
├── features/assignments/   queue, pickup, release, reassign dialogs
├── features/documents/     upload + list components
├── features/management/    dashboard, workload, performance, liability pages
├── layouts/ClaimantLayout.tsx, OfficerLayout.tsx, ManagerLayout.tsx
├── components/             shared UI: StatusBadge, ConfirmDialog, EmptyState, ErrorState, Money
│   └── ui/                 shadcn/ui generated components
└── lib/api.ts              Axios instance, auth header, 401 handling, ProblemDetail parsing
```

### 4.1 Routes (PROPOSED)

| Path | Role | Page |
|---|---|---|
| `/login`, `/register` | public | Login, claimant registration |
| `/` | any | Redirect to the role's home |
| `/claimant`, `/claimant/claims`, `/claimant/claims/new`, `/claimant/claims/:id` | CLAIMANT | Overview, my claims, submit, detail (timeline, documents, info response, withdraw) |
| `/officer`, `/officer/queue`, `/officer/claims`, `/officer/claims/:id`, `/officer/team` | OFFICER | Overview, shared queue, my claims, assessment page, team workload/performance (read-only, OQ-04) |
| `/manager`, `/manager/claims`, `/manager/claims/:id`, `/manager/workload`, `/manager/performance`, `/manager/liability` | MANAGER | Summary, all claims (search/filter), detail (approve/reject/reassign), reports |

Route guards are for user experience only. The backend enforces every rule. (CONFIRMED, owner)

### 4.2 Data and state (PROPOSED)
- **Auth:** `AuthContext` holds `{ user, token }`. The token is kept in memory and mirrored to `sessionStorage` so a page refresh keeps the session for the tab. Trade-off: readable by XSS; acceptable for a local assessment; noted in [ADR-0004](architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md).
- **HTTP:** `lib/api.ts` creates one Axios instance with `baseURL: '/api'`, adds `Authorization: Bearer <token>`, and on `401` clears auth and sends the user to `/login`. Errors are parsed as ProblemDetail (§8).
- **Server state:** TanStack Query. Query keys: `['claims', filters]`, `['claim', id]`, `['claim', id, 'timeline']`, `['claim', id, 'documents']`, `['queue']`, `['management', report]`, `['officers']`. Every mutation invalidates the keys it affects.
- **Freshness ("async nature" of claims):** claim detail, queue and dashboards use `refetchOnWindowFocus` (default) plus `refetchInterval: 30_000`. No websockets. ([ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md))
- **Dev proxy:** Vite `server.proxy` sends `/api` to `http://localhost:8080`, so no CORS is needed in dev. The backend still sets CORS from `APP_CORS_ALLOWED_ORIGINS`.

## 5. Database design

PostgreSQL, schema created only by Flyway migrations (`backend/src/main/resources/db/migration/V1__…sql`). Hibernate `ddl-auto=validate`. (PROPOSED) Based on the owner's suggested model (CONFIRMED as a suggestion), with these PROPOSED additions: `claims.current_officer_id`, `claims.currency`, `claims.version`, withdrawal/settlement columns, a `claim_information_requests` table, and `actor_role` in the audit log.

### 5.1 ERD

```mermaid
erDiagram
  USERS ||--o{ CLAIMS : "submits (claimant_id)"
  USERS ||--o{ CLAIMS : "currently handles (current_officer_id)"
  CLAIMS ||--o{ CLAIM_ASSIGNMENTS : "has history"
  USERS ||--o{ CLAIM_ASSIGNMENTS : "officer / assigned_by"
  CLAIMS ||--o{ CLAIM_DOCUMENTS : has
  USERS ||--o{ CLAIM_DOCUMENTS : uploads
  CLAIMS ||--o{ CLAIM_INFORMATION_REQUESTS : has
  CLAIM_INFORMATION_REQUESTS ||--o{ CLAIM_DOCUMENTS : "optional attachments"
  CLAIMS ||--o{ CLAIM_DECISIONS : has
  USERS ||--o{ CLAIM_DECISIONS : "decided_by"
  USERS ||--o{ AUDIT_LOG : "actor"

  USERS {
    bigint id PK
    varchar name
    varchar email UK "stored lower-case"
    varchar password_hash "BCrypt"
    varchar role "CLAIMANT|OFFICER|MANAGER"
    boolean active
    timestamptz created_at
  }
  CLAIMS {
    bigint id PK
    varchar claim_reference UK "CLM-YYYY-NNNNNN"
    bigint claimant_id FK
    varchar claim_type "MOTOR|PROPERTY"
    varchar market "OQ-05"
    char currency "ISO 4217, OQ-06"
    varchar status
    date incident_date
    text incident_description
    numeric estimated_loss "14,2"
    numeric settlement_amount "14,2 nullable"
    bigint current_officer_id FK "nullable"
    text withdrawal_reason "nullable"
    timestamptz withdrawn_at "nullable"
    timestamptz settled_at "nullable"
    bigint settled_by FK "nullable"
    bigint version "optimistic lock"
    timestamptz created_at
    timestamptz updated_at
  }
  CLAIM_ASSIGNMENTS {
    bigint id PK
    bigint claim_id FK
    bigint officer_id FK
    bigint assigned_by FK
    timestamptz assigned_at
    timestamptz released_at "nullable"
    text release_reason "nullable"
    varchar assignment_status "ACTIVE|RELEASED|REASSIGNED|COMPLETED"
  }
  CLAIM_DOCUMENTS {
    bigint id PK
    bigint claim_id FK
    bigint uploaded_by FK
    bigint information_request_id FK "nullable"
    varchar file_name "original, sanitised"
    varchar file_type "MIME type"
    bigint size_bytes
    varchar storage_path "relative key"
    timestamptz uploaded_at
  }
  CLAIM_INFORMATION_REQUESTS {
    bigint id PK
    bigint claim_id FK
    bigint requested_by FK
    text request_message
    timestamptz requested_at
    text response_message "nullable"
    bigint responded_by FK "nullable"
    timestamptz responded_at "nullable"
    varchar status "OPEN|RESPONDED|CLOSED"
  }
  CLAIM_DECISIONS {
    bigint id PK
    bigint claim_id FK
    varchar decision "APPROVED|REJECTED"
    text decision_reason
    numeric settlement_amount "nullable; required when APPROVED"
    bigint decided_by FK
    varchar decided_by_role "OFFICER|MANAGER"
    timestamptz decided_at
  }
  AUDIT_LOG {
    bigint id PK
    varchar entity_type "CLAIM|USER"
    bigint entity_id
    varchar action
    bigint actor_id FK "nullable for system"
    varchar actor_role
    jsonb details
    timestamptz created_at
  }
```

### 5.2 Constraints and indexes (PROPOSED)

| Table | Constraint / index | Why |
|---|---|---|
| all | `id BIGINT GENERATED ALWAYS AS IDENTITY`; `created_at timestamptz NOT NULL DEFAULT now()` | standard |
| users | `UNIQUE (email)`; `CHECK (role IN ('CLAIMANT','OFFICER','MANAGER'))` | login identity, RBAC |
| claims | `UNIQUE (claim_reference)`; `CHECK (claim_type IN ('MOTOR','PROPERTY'))`; `CHECK (status IN (…7 statuses…))`; `CHECK (estimated_loss >= 0)`; `CHECK (settlement_amount IS NULL OR settlement_amount > 0)` | domain validity |
| claims | `CHECK (status <> 'PENDING_ASSIGNMENT' OR current_officer_id IS NULL)` and `CHECK (status NOT IN ('UNDER_REVIEW','INFORMATION_REQUESTED','APPROVED') OR current_officer_id IS NOT NULL)` | DB-level guard that assignment matches status |
| claims | indexes on `(status)`, `(claimant_id, created_at DESC)`, `(current_officer_id, status)` | queue, "my claims", workload |
| claims | sequence `claim_reference_seq` | readable reference `CLM-<year>-<6 digits>` |
| claim_assignments | **partial unique index** `UNIQUE (claim_id) WHERE assignment_status = 'ACTIVE'` | second safety net: a claim can never have two active assignments |
| claim_assignments | index `(officer_id, assignment_status)` | workload |
| claim_information_requests | `CHECK (status IN ('OPEN','RESPONDED','CLOSED'))`; partial unique index `UNIQUE (claim_id) WHERE status = 'OPEN'` | at most one open request per claim |
| claim_decisions | `CHECK (decision IN ('APPROVED','REJECTED'))`; `CHECK (decision <> 'APPROVED' OR settlement_amount > 0)` | approval must carry an amount |
| audit_log | index `(entity_type, entity_id, created_at)`; append-only in code (no update/delete methods) | timeline, traceability |

Money is `NUMERIC(14,2)` in the DB and `BigDecimal` in Java; never `double`. Timestamps are `timestamptz` and `Instant`/`OffsetDateTime` in Java, serialised as ISO-8601 UTC. (PROPOSED)

### 5.3 Seed data (PROPOSED, [ADR-0009](architecture-decisions/ADR-0009-seeded-staff-accounts.md))
Staff accounts (at least 2 officers, 1 manager) are created at startup by an idempotent dev seeder that reads emails and passwords from environment variables and BCrypt-hashes them. No password or hash is committed to git. Optional demo claimant and demo claims are created only when `APP_SEED_DEMO_DATA=true`.

## 6. Authentication and authorization

([ADR-0004](architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md))

- **Passwords:** BCrypt via `PasswordEncoder` (strength 10, Spring default). (CONFIRMED: BCrypt)
- **Token:** signed JWT (HS256) with a secret from `APP_JWT_SECRET` (≥ 32 bytes). Access token only; no refresh token. (CONFIRMED: short-lived access token only.) Lifetime from `APP_JWT_TTL_MINUTES`, default 30. (PROPOSED)
- **Claims in the token:** `sub` = user id, `email`, `name`, `roles` = `["OFFICER"]`, `iat`, `exp`, `iss` = `claims-platform`.
- **Issuing:** `NimbusJwtEncoder` with the secret key, in the `auth` module.
- **Verifying:** Spring Security OAuth2 Resource Server, `NimbusJwtDecoder.withSecretKey(key).build()`, and a `JwtAuthenticationConverter` that maps the `roles` claim to `ROLE_<role>` authorities.
- **Session:** stateless (`SessionCreationPolicy.STATELESS`); CSRF disabled because there are no cookies. (PROPOSED)

### 6.1 Three layers of authorization (CONFIRMED that it is server-side; layering PROPOSED)
1. **URL rules** in `SecurityFilterChain`: `/api/auth/register` and `/api/auth/login` public; `/api/management/workload` and `/api/management/performance` → `OFFICER` or `MANAGER` (OQ-04); other `/api/management/**` → `MANAGER`; `/api/assignments/**` → `OFFICER` or `MANAGER`; everything else authenticated.
2. **Method rules** with `@PreAuthorize("hasRole('OFFICER')")` etc. on application services.
3. **Ownership checks** in application services (resource-level), using the current user id from the JWT:
   - Claimant may read/act only if `claim.claimantId == currentUser.id`; otherwise **404** (do not reveal that the claim exists). (PROPOSED)
   - Officer may act only if `claim.currentOfficerId == currentUser.id`; otherwise **403**. Officer may read a claim that is in the queue or assigned to them; otherwise **403**. (PROPOSED)
   - Manager may read all claims and approve/reject/reassign any eligible claim. (CONFIRMED)

### 6.2 Auth request flow

```mermaid
sequenceDiagram
  autonumber
  participant B as Browser (React)
  participant F as Spring Security filter chain
  participant A as AuthController
  participant S as AuthService
  participant DB as PostgreSQL
  B->>A: POST /api/auth/login {email, password}
  A->>S: login(email, password)
  S->>DB: find user by email
  S->>S: BCrypt.matches(password, hash) and active
  S-->>A: JWT (HS256, exp = now + TTL)
  A-->>B: 200 {accessToken, expiresAt, user}
  Note over B: store token in AuthContext (+ sessionStorage)
  B->>F: GET /api/claims  Authorization: Bearer <JWT>
  F->>F: BearerTokenAuthenticationFilter → NimbusJwtDecoder (signature, exp)
  F->>F: map roles claim → ROLE_*, URL rule check
  F->>A: request reaches controller (authenticated principal)
  Note over A: service applies @PreAuthorize + ownership check
  A-->>B: 200 page of claims (role-scoped)
  B->>F: request with expired/invalid token
  F-->>B: 401 ProblemDetail → frontend clears auth, shows /login
```

## 7. Claim lifecycle

The states and allowed transitions are CONFIRMED (owner). Guards marked PROPOSED fill gaps; open points reference OQ IDs. Any transition not listed returns **409 Conflict** with code `INVALID_STATE_TRANSITION`.

| From | Action (endpoint) | To | Who | Guards / side effects |
|---|---|---|---|---|
| — | submit (`POST /api/claims`) | PENDING_ASSIGNMENT | CLAIMANT | creates claim + reference; audit `CLAIM_SUBMITTED` |
| PENDING_ASSIGNMENT | pickup (`POST /claims/{id}/assign`) | UNDER_REVIEW | OFFICER (self) | atomic conditional update ([ADR-0005](architecture-decisions/ADR-0005-atomic-claim-assignment.md)); new ACTIVE assignment; audit `CLAIM_ASSIGNED` |
| PENDING_ASSIGNMENT | withdraw (`POST /claims/{id}/withdraw`) | WITHDRAWN | CLAIMANT (owner of claim) | reason required; audit `CLAIM_WITHDRAWN` |
| UNDER_REVIEW | request info | INFORMATION_REQUESTED | OFFICER (assigned) | message required; creates OPEN info request; audit `INFORMATION_REQUESTED` |
| INFORMATION_REQUESTED | respond info | UNDER_REVIEW | CLAIMANT (owner) | response text required; request → RESPONDED; audit `INFORMATION_PROVIDED` |
| UNDER_REVIEW | approve | APPROVED | OFFICER (assigned) or MANAGER (any) | settlement amount > 0 required; reason optional; decision row with `decided_by_role`; audit `CLAIM_APPROVED` |
| UNDER_REVIEW | reject | REJECTED | OFFICER (assigned) or MANAGER (any) | reason required (PROPOSED); assignment → COMPLETED; audit `CLAIM_REJECTED` |
| INFORMATION_REQUESTED | approve / reject | APPROVED / REJECTED | MANAGER only | PROPOSED default for OQ-01 (manager override while waiting); open request is closed as part of the decision |
| APPROVED | settle | SETTLED | OFFICER (assigned) | amount was fixed at approval (OQ-02); sets `settled_at/by`; assignment → COMPLETED; audit `CLAIM_SETTLED` |
| UNDER_REVIEW | release | PENDING_ASSIGNMENT | OFFICER (assigned, own only) | reason required; assignment → RELEASED with `released_at`, `release_reason`; `current_officer_id = null`; audit `CLAIM_RELEASED` |
| UNDER_REVIEW, INFORMATION_REQUESTED | reassign | same status | MANAGER | target must be an active officer different from current; old assignment → REASSIGNED; new ACTIVE assignment with `assigned_by = manager`; audit `CLAIM_REASSIGNED` |

Not allowed (PROPOSED defaults): release while `INFORMATION_REQUESTED` (OQ-03); manager requesting information or settling (CONFIRMED, owner: don't assume); any change after `WITHDRAWN`, `REJECTED`, `SETTLED`.

```mermaid
stateDiagram-v2
  [*] --> PENDING_ASSIGNMENT: claimant submits
  PENDING_ASSIGNMENT --> UNDER_REVIEW: officer picks up (atomic)
  PENDING_ASSIGNMENT --> WITHDRAWN: claimant withdraws (reason)
  UNDER_REVIEW --> PENDING_ASSIGNMENT: assigned officer releases (reason)
  UNDER_REVIEW --> INFORMATION_REQUESTED: assigned officer requests info
  INFORMATION_REQUESTED --> UNDER_REVIEW: claimant responds
  UNDER_REVIEW --> APPROVED: officer (assigned) / manager
  UNDER_REVIEW --> REJECTED: officer (assigned) / manager
  INFORMATION_REQUESTED --> APPROVED: manager override (PROPOSED, OQ-01)
  INFORMATION_REQUESTED --> REJECTED: manager override (PROPOSED, OQ-01)
  APPROVED --> SETTLED: assigned officer settles
  WITHDRAWN --> [*]
  REJECTED --> [*]
  SETTLED --> [*]
  note right of UNDER_REVIEW: manager may reassign to another officer (status unchanged)
```

## 8. API

REST over HTTP, JSON, base path `/api`. The backend defines the contract (code-first); the request/response shapes in the feature specs are the agreed contract, and the optional OpenAPI document generated from code (ticket 033) is the machine-readable copy. (PROPOSED; answers the brief's "who defines the contract")

### 8.1 Conventions (PROPOSED)
Decision record: [ADR-0010](architecture-decisions/ADR-0010-dtos-and-problem-details.md).
- Success: the resource DTO itself (no envelope). Lists: `PageResponse<T>` = `{ "content": [...], "page": 0, "size": 20, "totalElements": 57, "totalPages": 3 }`. Query params `page` (0-based), `size` (default 20, max 100), `sort` (whitelisted fields).
- Errors: RFC 9457 Problem Details (`application/problem+json`): `type`, `title`, `status`, `detail`, `instance`, plus `code` (stable machine code) and, for validation, `errors: [{ "field": "...", "message": "..." }]`.
- Status codes: 200 OK, 201 Created (+ `Location`), 204 No Content, 400 validation, 401 unauthenticated, 403 forbidden, 404 not found (also for claimant accessing another's claim), 409 conflict (invalid transition, already assigned, duplicate email), 413 file too large, 415 unsupported file type.
- Commands that change claim state are `POST /api/claims/{id}/<action>` (task-style endpoints). This keeps one clear endpoint per lifecycle transition.

### 8.2 Endpoint index

| Method & path | Role(s) | Spec |
|---|---|---|
| `POST /api/auth/register` | public | [auth](feature-specs/auth-and-authorization.md) |
| `POST /api/auth/login` | public | auth |
| `GET /api/auth/me` | any | auth |
| `GET /api/users/officers` | MANAGER | [assignment](feature-specs/claim-assignment.md) |
| `GET /api/config/markets` | any | [submission](feature-specs/claim-submission.md) |
| `POST /api/claims` | CLAIMANT | submission |
| `GET /api/claims` | all (role-scoped) | submission |
| `GET /api/claims/{id}` | all (role-scoped) | submission |
| `GET /api/claims/{id}/timeline` | all (role-scoped) | [audit-log](feature-specs/audit-log.md) |
| `POST /api/claims/{id}/withdraw` | CLAIMANT | [withdrawal](feature-specs/claim-withdrawal.md) |
| `GET /api/assignments/queue` | OFFICER, MANAGER | assignment |
| `POST /api/claims/{id}/assign` | OFFICER | assignment |
| `POST /api/claims/{id}/release` | OFFICER | assignment |
| `POST /api/claims/{id}/reassign` | MANAGER | assignment |
| `GET /api/claims/{id}/assignments` | OFFICER (own/queue), MANAGER | assignment |
| `POST /api/claims/{id}/request-information` | OFFICER | [assessment](feature-specs/claim-assessment.md) |
| `POST /api/claims/{id}/respond-information` | CLAIMANT | assessment |
| `GET /api/claims/{id}/information-requests` | all (role-scoped) | assessment |
| `POST /api/claims/{id}/approve` | OFFICER, MANAGER | assessment |
| `POST /api/claims/{id}/reject` | OFFICER, MANAGER | assessment |
| `POST /api/claims/{id}/settle` | OFFICER | assessment |
| `POST /api/claims/{id}/documents` (multipart) | CLAIMANT (own; OQ-11) | [documents](feature-specs/document-management.md) |
| `GET /api/claims/{id}/documents` | all (role-scoped) | documents |
| `GET /api/claims/{id}/documents/{documentId}/content` | all (role-scoped) | documents |
| `GET /api/management/dashboard` | MANAGER | [dashboard](feature-specs/management-dashboard.md) |
| `GET /api/management/workload` | MANAGER, OFFICER (read-only, OQ-04) | dashboard |
| `GET /api/management/performance` | MANAGER, OFFICER (read-only, OQ-04) | [reporting](feature-specs/reporting-and-liability-exposure.md) |
| `GET /api/management/liability-exposure` | MANAGER | reporting |

Officer access to team workload/performance: the brief says *claims staff* should "see their team's workload and performance" (CONFIRMED, brief). The owner lists these views under Manager but does not forbid officers, and the brief wins on requirements. Default (PROPOSED, OQ-04): officers get **read-only** access to `workload` and `performance` (shown as a "Team" page in the officer layout); `dashboard` and `liability-exposure` stay MANAGER-only.

## 9. Atomic pickup (sequence)

([ADR-0005](architecture-decisions/ADR-0005-atomic-claim-assignment.md))

```mermaid
sequenceDiagram
  autonumber
  participant O1 as Officer A
  participant O2 as Officer B
  participant API as AssignmentService (@Transactional)
  participant DB as PostgreSQL
  par both click "Pick up" on claim 42
    O1->>API: POST /api/claims/42/assign
  and
    O2->>API: POST /api/claims/42/assign
  end
  API->>DB: UPDATE claims SET status='UNDER_REVIEW', current_officer_id=A, version=version+1, updated_at=now() WHERE id=42 AND status='PENDING_ASSIGNMENT'
  DB-->>API: 1 row updated (A wins, row lock held until commit)
  API->>DB: UPDATE claims … current_officer_id=B … WHERE id=42 AND status='PENDING_ASSIGNMENT'
  Note over DB: B's statement waits for A's row lock, then re-checks WHERE on the committed row
  API->>DB: INSERT claim_assignments (ACTIVE, officer A), INSERT audit_log (CLAIM_ASSIGNED)
  API->>DB: COMMIT (A)
  DB-->>API: 0 rows updated (B loses: status is now UNDER_REVIEW)
  API-->>O1: 200 ClaimDetail (UNDER_REVIEW, assigned to A)
  API-->>O2: 409 ProblemDetail code=CLAIM_ALREADY_ASSIGNED
  Note over DB: partial unique index (one ACTIVE assignment per claim) is a second safety net
```

PostgreSQL behaviour relied on: under READ COMMITTED, a second `UPDATE` on a row locked by another transaction waits, then re-evaluates its `WHERE` clause against the updated row (https://www.postgresql.org/docs/17/transaction-iso.html#XACT-READ-COMMITTED).

## 10. Synchronous vs asynchronous (CONFIRMED: no Kafka; details PROPOSED)

| Operation | Mode | Why |
|---|---|---|
| Submit, pickup, release, reassign, request/respond info, approve, reject, settle, withdraw | synchronous, one DB transaction | the user needs an immediate, definite answer; atomicity; audit in the same transaction |
| Audit log write | synchronous, same transaction | audit must never be lost or disagree with the data |
| Reporting | synchronous read queries | small data set; always current; no stale projections |
| Notifications (optional, not in MVP) | Spring `@Async` after commit (`@TransactionalEventListener(phase = AFTER_COMMIT)`) | non-critical; must not slow or roll back the main action |
| Status updates to the browser | polling via TanStack Query (30 s + on focus) | simple; no websocket infrastructure |

What would become event-driven later (with Kafka + transactional outbox) is listed in [ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md).

## 11. Document storage

Local disk under `APP_STORAGE_DIR` (default `./data/uploads`, git-ignored), files saved as `<claimId>/<uuid>.<ext>`; metadata in `claim_documents`. Download only through the authorized API. Allowed types and size limit: see [document-management spec](feature-specs/document-management.md). ([ADR-0008](architecture-decisions/ADR-0008-local-disk-document-storage.md))

## 12. Answers to the brief's design questions (for the walkthrough)

| Brief question | Short answer | Where |
|---|---|---|
| Core entities and relations? | User, Claim (aggregate root), ClaimAssignment (history), ClaimInformationRequest, ClaimDocument, ClaimDecision, AuditLog | §5 |
| One service or more? | One modular monolith; clear module boundaries so a module could be split out later | ADR-0001 |
| Sync vs event-driven? | All state changes synchronous; optional async notifications; events deferred | §10, ADR-0007 |
| Contract owner? | Backend defines it (code-first DTOs), documented in feature specs, optional OpenAPI | §8 |
| Async nature of claims across tiers? | The long-running process is modelled as persisted states; the UI polls/refetches; nothing waits on a socket | §4.2, §7 |
| What does an officer need to see? | Shared queue (oldest first), "my claims" by status, open info requests, documents, timeline | claim-assignment, claim-assessment specs |
| What must the system know about liability? | Open estimated exposure, approved-not-settled amounts, settled amounts, per currency (and market) | reporting spec |

## 13. Key decisions (index)

| ADR | Decision |
|---|---|
| [0001](architecture-decisions/ADR-0001-modular-monolith.md) | Modular monolith organised by business module |
| [0002](architecture-decisions/ADR-0002-technology-baseline-and-versions.md) | Java 21, Spring Boot 4.1.x, PostgreSQL 17, React 19 + Vite 8 + Tailwind 4 + React Router 8 |
| [0003](architecture-decisions/ADR-0003-flyway-for-migrations.md) | Flyway with plain SQL migrations |
| [0004](architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md) | JWT access token, BCrypt, RBAC via Spring Security resource server |
| [0005](architecture-decisions/ADR-0005-atomic-claim-assignment.md) | Conditional UPDATE for atomic pickup + partial unique index |
| [0006](architecture-decisions/ADR-0006-react-instead-of-angular.md) | React instead of the brief's preferred Angular |
| [0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md) | REST only, no Kafka |
| [0008](architecture-decisions/ADR-0008-local-disk-document-storage.md) | Local disk document storage |
| [0009](architecture-decisions/ADR-0009-seeded-staff-accounts.md) | Seeded staff accounts, no staff admin |
| [0010](architecture-decisions/ADR-0010-dtos-and-problem-details.md) | DTOs only + RFC 9457 ProblemDetail errors |
| [0011](architecture-decisions/ADR-0011-claim-state-machine-in-domain.md) | Lifecycle as an explicit transition table in the domain |
| [0012](architecture-decisions/ADR-0012-audit-log-same-transaction.md) | Audit log written synchronously in the same transaction |
