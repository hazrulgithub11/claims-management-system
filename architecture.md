# Architecture

> Single source for stack, module layout, data model, auth, API shape, and diagrams.  
> Feature-level contracts live in `feature-specs/`. Decisions live in `architecture-decisions/`.  
> **Status:** **CONFIRMED** / **PROPOSED** / **OPEN**

## 1. Stack

### Verified versions (checked against public registries / docs, 2026-11-29)

| Component | Pin (proposed) | Notes |
| --- | --- | --- |
| Java | **21** (LTS) | **CONFIRMED** by owner |
| Spring Boot | **4.1.3** | **PROPOSED.** Spring Boot has **no official “LTS” label**. Line 3.5 OSS ended 2026-06-30 (latest 3.5.16). Current OSS lines: 4.0 / 4.1 / 4.2.0. Pin **4.1.3** for Java 21 + longer OSS window than 4.0; alternatively 4.2.0 if team wants newest. Both support Java 21. |
| Spring Security + JWT | Boot-managed | Short-lived access token only (**CONFIRMED**) |
| PostgreSQL | **16** (Docker image) | **PROPOSED** image tag for local Compose |
| Flyway | Boot-managed / Flyway 10+ | **PROPOSED** migration tool (chosen over Liquibase). See ADR-002 |
| Maven | 3.9.x | **PROPOSED** |
| React | **19.3.x** | **CONFIRMED** React (not Angular). npm latest at check: 19.3.1 |
| TypeScript | **5.x** (or project default from Vite template) | **PROPOSED** — npm also publishes newer majors; pin to whatever `create vite` React-TS template resolves unless incompatible |
| Vite | **8.x** | **PROPOSED** (npm latest at check: 8.4.0) |
| Tailwind CSS | **4.x** | **PROPOSED** (npm latest at check: 4.3.5). shadcn/ui documents full Tailwind v4 + React 19 support |
| shadcn/ui | latest CLI | **CONFIRMED** component approach; uses Sonner for toasts on new projects |
| TanStack Query | **v5** | **CONFIRMED** major; npm latest at check: 5.108.x |
| React Router | v6/v7 as template default | **PROPOSED** — use current stable with Vite React template |
| Axios | current stable | **CONFIRMED** HTTP client choice |
| Testing (backend) | JUnit 5 + Spring Boot Test + MockMvc / `@DataJpaTest` | **PROPOSED** |
| Testing (frontend) | Vitest + Testing Library | **PROPOSED** |

Compatibility note: **Tailwind v4 + shadcn/ui + React 19 + Vite** is an officially documented path (shadcn Tailwind v4 / Vite guides). TanStack Query v5 is compatible with React 19.

## 2. System shape — modular monolith (**CONFIRMED**)

One deployable Spring Boot app + one React SPA. Domain packages, not microservices. Rationale: ADR-001.

```mermaid
flowchart TB
  subgraph client [React SPA]
    CL[Claimant layout]
    OL[Officer layout]
    ML[Manager layout]
    API_C[Axios + TanStack Query]
    CL --> API_C
    OL --> API_C
    ML --> API_C
  end

  subgraph backend [Spring Boot modular monolith]
    AUTH[auth]
    USERS[users]
    CLAIMS[claims]
    ASSIGN[assignments]
    DOCS[documents]
    DECISIONS[decisions]
    MGMT[management]
    AUDIT[audit]
    SEC[security / JWT filter]
  end

  DB[(PostgreSQL)]
  DISK[(Local document disk)]

  API_C -->|REST /api/* + Bearer JWT| SEC
  SEC --> AUTH
  SEC --> CLAIMS
  SEC --> ASSIGN
  SEC --> DOCS
  SEC --> DECISIONS
  SEC --> MGMT
  AUTH --> USERS
  CLAIMS --> DB
  ASSIGN --> DB
  DOCS --> DB
  DOCS --> DISK
  DECISIONS --> DB
  MGMT --> DB
  AUDIT --> DB
  CLAIMS --> AUDIT
  ASSIGN --> AUDIT
  DECISIONS --> AUDIT
```

### Backend package layout (**PROPOSED** mirroring confirmed modules)

```
backend/
  src/main/java/.../claims/
    auth/
    users/
    claims/
    assignments/
    documents/
    decisions/
    management/
    audit/
    common/          # ApiResponse, errors, pagination
  src/main/resources/
    db/migration/    # Flyway
    application.yml
```

### Frontend layout (**CONFIRMED**)

```
frontend/src/
  app/{router.tsx,providers.tsx}
  features/{auth,claims,assignments,documents,management}
  layouts/{ClaimantLayout,OfficerLayout,ManagerLayout}.tsx
  components/
  lib/api.ts
```

## 3. Database design

Canonical entity list: `docs/implementation-spec.md` (Data model). ERD below includes the **info request/response** entity the owner required.

### Entity-relationship diagram

```mermaid
erDiagram
  USER ||--o{ CLAIM : submits
  USER ||--o{ CLAIM_ASSIGNMENT : officer
  USER ||--o{ CLAIM_DOCUMENT : uploads
  USER ||--o{ CLAIM_DECISION : decides
  USER ||--o{ AUDIT_LOG : acts
  USER ||--o{ CLAIM_INFORMATION_REQUEST : requests
  CLAIM ||--o{ CLAIM_ASSIGNMENT : has
  CLAIM ||--o{ CLAIM_DOCUMENT : has
  CLAIM ||--o{ CLAIM_DECISION : has
  CLAIM ||--o{ CLAIM_INFORMATION_REQUEST : has
  CLAIM_INFORMATION_REQUEST ||--o| CLAIM_INFORMATION_RESPONSE : answered_by

  USER {
    uuid id PK
    string name
    string email UK
    string password_hash
    string role
    boolean active
    timestamptz created_at
  }

  CLAIM {
    uuid id PK
    string claim_reference UK
    uuid claimant_id FK
    string claim_type
    string market
    string status
    date incident_date
    text incident_description
    numeric estimated_loss
    numeric settlement_amount
    timestamptz created_at
    timestamptz updated_at
  }

  CLAIM_ASSIGNMENT {
    uuid id PK
    uuid claim_id FK
    uuid officer_id FK
    uuid assigned_by FK
    timestamptz assigned_at
    timestamptz released_at
    text release_reason
    string assignment_status
  }

  CLAIM_DOCUMENT {
    uuid id PK
    uuid claim_id FK
    uuid uploaded_by FK
    string file_name
    string file_type
    string storage_path
    timestamptz uploaded_at
  }

  CLAIM_DECISION {
    uuid id PK
    uuid claim_id FK
    string decision
    text decision_reason
    numeric settlement_amount
    uuid decided_by FK
    timestamptz decided_at
  }

  CLAIM_INFORMATION_REQUEST {
    uuid id PK
    uuid claim_id FK
    uuid requested_by FK
    text message
    string status
    timestamptz requested_at
  }

  CLAIM_INFORMATION_RESPONSE {
    uuid id PK
    uuid request_id FK
    uuid responded_by FK
    text message
    timestamptz responded_at
  }

  AUDIT_LOG {
    uuid id PK
    string entity_type
    uuid entity_id
    string action
    uuid actor_id FK
    jsonb details
    timestamptz created_at
  }
```

### Indexes / constraints (**PROPOSED**)

- Unique: `user.email`, `claim.claim_reference`
- Index: `claim(status)`, `claim(claimant_id)`, `claim_assignment(claim_id, assignment_status)`, `audit_log(entity_type, entity_id)`
- Check / enum-like constraints for `role`, `claim_type`, `status`, `assignment_status`
- Partial unique index **or** transactional conditional update so only one `ACTIVE` assignment per claim (see ADR-004)

### Markets (**OPEN**)

Brief says “six markets” but does not name them. **PROPOSED** seed set for MVP (replace if panel clarifies): `SG`, `HK`, `MY`, `TH`, `VN`, `ID`. Document in seed migration comments.

## 4. Claim lifecycle state machine (**CONFIRMED**)

```mermaid
stateDiagram-v2
  [*] --> PENDING_ASSIGNMENT: claimant submits

  PENDING_ASSIGNMENT --> UNDER_REVIEW: officer pickup / manager reassign
  PENDING_ASSIGNMENT --> WITHDRAWN: claimant withdraws (reason)

  UNDER_REVIEW --> INFORMATION_REQUESTED: officer requests info
  INFORMATION_REQUESTED --> UNDER_REVIEW: claimant responds
  UNDER_REVIEW --> APPROVED: approve (reason)
  UNDER_REVIEW --> REJECTED: reject (reason)
  UNDER_REVIEW --> PENDING_ASSIGNMENT: officer releases (reason)

  APPROVED --> SETTLED: record settlement

  WITHDRAWN --> [*]
  REJECTED --> [*]
  SETTLED --> [*]
```

Invalid transitions must return **409 Conflict** (or **422**) with a clear error code — see `code-standards.md`.

## 5. Authentication & authorization

| Concern | Decision | Status |
| --- | --- | --- |
| Password hashing | BCrypt | **CONFIRMED** |
| Token | Short-lived JWT access token only (no refresh in MVP) | **CONFIRMED** |
| Roles | `CLAIMANT`, `OFFICER`, `MANAGER` RBAC | **CONFIRMED** |
| Enforcement | Method security + service-layer ownership checks | **CONFIRMED** must be server-side |

### Request / auth flow

```mermaid
sequenceDiagram
  participant U as Browser SPA
  participant API as Spring Boot
  participant DB as PostgreSQL

  U->>API: POST /api/auth/login {email,password}
  API->>DB: load user by email
  API->>API: BCrypt verify + issue JWT
  API-->>U: 200 {accessToken, expiresIn, user}

  U->>API: API call Authorization: Bearer accessToken
  API->>API: validate JWT signature/exp/role
  alt authorized
    API->>DB: business transaction + audit
    API-->>U: 2xx ApiResponse
  else forbidden / invalid transition
    API-->>U: 401 / 403 / 409
  end
```

Detail: `feature-specs/auth-and-authorization.md`, ADR-003.

## 6. API conventions

- Prefix: `/api`
- DTOs only (no entity leak)
- Envelope: see `code-standards.md`
- Endpoints: listed per feature under `feature-specs/` (do not duplicate full catalogs here)
- Pagination on list endpoints where volume warrants (`GET /api/claims`, queue, management lists)

## 7. Document storage

Local filesystem path from env (`DOCUMENT_STORAGE_PATH`). Metadata in `claim_document`. See ADR-007 and `feature-specs/document-management.md`.

## 8. Reporting

DB aggregates only — never fabricate. Formulas: `feature-specs/reporting-and-liability-exposure.md`.

## 9. Key decisions (index)

| ADR | Topic |
| --- | --- |
| [001](architecture-decisions/001-modular-monolith.md) | Modular monolith |
| [002](architecture-decisions/002-spring-boot-postgres-flyway.md) | Spring Boot + PostgreSQL + Flyway |
| [003](architecture-decisions/003-jwt-bcrypt-rbac.md) | JWT + BCrypt + RBAC |
| [004](architecture-decisions/004-atomic-assignment-locking.md) | Atomic assignment locking |
| [005](architecture-decisions/005-react-instead-of-angular.md) | React vs Angular |
| [006](architecture-decisions/006-rest-only-no-kafka.md) | REST only, no Kafka |
| [007](architecture-decisions/007-local-disk-document-storage.md) | Local disk documents |
| [008](architecture-decisions/008-seeded-staff-no-admin-screens.md) | No staff management screens |

## 10. What becomes event-driven later

See ADR-006. Candidates after MVP: claim-status-changed notifications, audit fan-out, reporting projections, document virus-scan pipeline. Not in assessment MVP.
