# Code Standards

> Single source for **how code is written** in this repo. Architecture and boundaries: [architecture.md](architecture.md). Workflow: [ai-workflow-rules.md](ai-workflow-rules.md). Everything here is **PROPOSED** unless marked CONFIRMED; change it only by recording why in an ADR or the progress tracker.

## 1. General
- Keep it simple. No dependency without a clear need (CONFIRMED, owner: "no unnecessary deps"). Adding a dependency = note it in the PR/commit message and in [progress-tracker.md](progress-tracker.md).
- No placeholder buttons for critical features (CONFIRMED, owner). If something is not built, hide it.
- No dead code, no commented-out code, no `TODO` without a ticket number (`TODO(#015): …`).
- English names. No insurer branding, logos or proprietary text (CONFIRMED, brief).
- Never claim something works without running it (CONFIRMED, owner).

## 2. Backend — Java 21 / Spring Boot 4.1

### 2.1 Structure
Package per module, then layer (see [architecture.md §3.1](architecture.md#31-inside-each-module-proposed)):
```text
com.claimsplatform.claims.api.ClaimController
com.claimsplatform.claims.api.dto.CreateClaimRequest
com.claimsplatform.claims.application.ClaimService
com.claimsplatform.claims.domain.Claim / ClaimStatus / ClaimTransition
com.claimsplatform.claims.infrastructure.ClaimRepository
com.claimsplatform.shared.error.GlobalExceptionHandler
```

### 2.2 Naming
| Thing | Convention | Example |
|---|---|---|
| Classes | PascalCase, role suffix | `AssignmentService`, `ClaimController`, `ClaimRepository` |
| Request/response DTOs | `record`, suffix `Request` / `Response` | `ReleaseClaimRequest`, `ClaimDetailResponse` |
| Enums | singular, UPPER_SNAKE values | `ClaimStatus.UNDER_REVIEW` |
| Methods | verbs, business language | `pickUp`, `release`, `requestInformation` |
| Exceptions | suffix `Exception`, one per error `code` family | `InvalidStateTransitionException` |
| Tests | `<Class>Test` (unit), `<Feature>IT` (integration); method names describe behaviour | `releasedClaimReturnsToPendingAssignment()` |

### 2.3 Style rules
- Constructor injection only (`final` fields). No field `@Autowired`.
- No Lombok (records cover DTOs; entities written by hand). Keeps the code explainable line by line.
- Entities: `protected` no-arg constructor for JPA; no public setters for state — change state through domain methods (`claim.apply(ClaimTransition.RELEASE)`), which enforce the transition table.
- `@Transactional` on application-service public methods that write; `@Transactional(readOnly = true)` on reads. Never on controllers.
- Use `Instant` for timestamps (UTC), `LocalDate` for `incidentDate`, `BigDecimal` with scale 2 for money (`RoundingMode.HALF_UP` only where rounding is explicit).
- Use an injectable `Clock` bean for "now" so tests can control time.
- Jackson 3 (`tools.jackson.*`). Do not import `com.fasterxml.jackson.databind`.
- Boot 4 starters only (see [architecture.md §1.1](architecture.md#11-backend)).
- Logging: SLF4J, parameterised messages; log ids, never passwords, tokens or document content.

### 2.4 API response conventions
Defined once in [architecture.md §8.1](architecture.md#81-conventions-proposed) and [ADR-0010](architecture-decisions/ADR-0010-dtos-and-problem-details.md). In short: DTOs only, plain body on success, `PageResponse<T>` for lists, RFC 9457 ProblemDetail with `code` on errors, money as 2-decimal strings, timestamps ISO-8601 UTC.

### 2.5 Error handling
- Throw domain exceptions from services; map them only in `GlobalExceptionHandler`.
- Each error has a stable `code` (UPPER_SNAKE). Codes used so far: `VALIDATION_FAILED`, `UNAUTHENTICATED`, `FORBIDDEN`, `INVALID_CREDENTIALS`, `EMAIL_ALREADY_REGISTERED`, `CLAIM_NOT_FOUND`, `DOCUMENT_NOT_FOUND`, `CLAIM_NOT_ASSIGNED_TO_YOU`, `INVALID_STATE_TRANSITION`, `CLAIM_ALREADY_ASSIGNED`, `CONCURRENT_MODIFICATION`, `INVALID_REASSIGNMENT_TARGET`, `DOCUMENTS_LOCKED`, `DOCUMENT_LIMIT_REACHED`, `FILE_TOO_LARGE`, `UNSUPPORTED_FILE_TYPE`, `INTERNAL_ERROR`. Add new codes to this list.
- Unknown exceptions → 500 `INTERNAL_ERROR` with a generic `detail`; full stack trace only in server logs.

### 2.6 Validation
- Bean Validation annotations on request DTOs (`@NotBlank`, `@Size`, `@Positive`, `@Digits(integer=12, fraction=2)`, `@PastOrPresent`, `@Email`) + `@Valid` in controllers.
- Business rules (status, ownership) are checked in services/domain, not with annotations.
- Limits come from the feature specs; keep them identical in the frontend zod schemas.

### 2.7 Security practices
- Every endpoint is protected by default; public endpoints are listed explicitly (only register and login).
- Ownership checks in services, always using the authenticated user id from the JWT, never an id from the request body.
- Secrets only from environment variables (`APP_JWT_SECRET`, DB password, seed passwords). Nothing secret in `application.yml` defaults or in git. `.env` is git-ignored; `.env.example` has placeholders only.
- BCrypt for passwords; never log or return hashes.
- Uploaded files: whitelist types, size limits, random stored names, no static serving.
- SQL only through JPA/parameterised queries; no string concatenation.
- CORS: explicit origins from `APP_CORS_ALLOWED_ORIGINS`; no `*` with credentials.

### 2.8 Database conventions
- Flyway migrations `V<n>__<snake_description>.sql` in `backend/src/main/resources/db/migration`. Never edit an applied migration (see ADR-0003 for the local-only exception).
- Tables plural snake_case (`claim_assignments`); columns snake_case; PK `id`; FK `<entity>_id`.
- Constraint names: `pk_<table>`, `fk_<table>_<column>`, `uq_<table>_<columns>`, `ck_<table>_<rule>`, `idx_<table>_<columns>`.
- `timestamptz` for timestamps, `NUMERIC(14,2)` for money, `VARCHAR` + CHECK for enums (not PostgreSQL enum types — easier to change).
- `spring.jpa.hibernate.ddl-auto=validate`; `spring.jpa.open-in-view=false`.

## 3. Frontend — React 19 / TypeScript / Vite 8

### 3.1 Structure
As in [architecture.md §4](architecture.md#4-frontend-architecture). Inside a feature:
```text
features/claims/
├── api.ts            typed request functions (use lib/api.ts instance)
├── queries.ts        TanStack Query hooks + query-key factory (claimKeys)
├── schemas.ts        zod schemas for forms
├── types.ts          DTO types mirroring backend responses
├── components/       feature components
└── pages/            route components
```

### 3.2 Rules
- TypeScript `strict: true`. No `any` (use `unknown` + narrowing). Types for every API response.
- Components: PascalCase files, one exported component per file, function components only.
- Hooks: `useXxx`; server data only through TanStack Query hooks; no `useEffect` + `fetch` for data.
- Query keys from a factory: `claimKeys.detail(id)`; mutations `invalidateQueries` on success.
- Auth state only in `AuthContext`; no Redux, no other global store (CONFIRMED, owner).
- Forms: react-hook-form + zod; show field errors from both zod and ProblemDetail `errors[]`.
- Every data view handles loading (skeleton), empty (EmptyState), and error (ErrorState with retry). (CONFIRMED, owner)
- Destructive or irreversible actions (withdraw, release, reject, approve, settle, reassign) use a confirm dialog; reason fields are required in the dialog. (CONFIRMED, owner: confirm dialogs)
- Toasts (sonner) for action results. Status shown with one shared `StatusBadge` component.
- Show action buttons from `allowedActions`; never hard-code role logic that the backend already decides.
- Money via one `formatMoney(amount: string, currency)` helper using `Intl.NumberFormat`; never `parseFloat` for arithmetic.
- Accessibility: labels on inputs, buttons with text, keyboard-usable dialogs (shadcn/Radix gives this).
- Styling: Tailwind utility classes; neutral palette; no brand colours or logos of any real insurer.
- Don't edit generated `components/ui/*` files except for small theme tweaks.

## 4. API contract between tiers
- The backend DTOs are the contract. The frontend `types.ts` files mirror the DTOs in the feature specs. When a DTO changes, update the spec, the backend and the frontend type in the same commit.

## 5. Configuration
- Backend reads env vars listed in [.env.example](.env.example) via `application.yml` placeholders (`${APP_JWT_SECRET}`) and a typed `@ConfigurationProperties` record (`AppProperties`).
- Frontend needs no secrets. Optional `VITE_API_BASE_URL` (default `/api` through the Vite proxy).

## 6. Comments and docs
- Comment *why*, not *what*. Public application-service methods get a one-line Javadoc naming the rule they enforce (e.g. "Owner rule 6: release only own claim").
- Behaviour changes → update the feature spec in the same commit.

## 7. Git
- Conventional Commits: `feat(claims): add withdraw endpoint (#013)`, `fix(assignments): return 409 on lost pickup race`, `test(…)`, `docs(…)`, `chore(…)`, `refactor(…)`.
- One ticket per branch/commit series; small commits that compile and pass tests. Meaningful history is a brief deliverable (CONFIRMED).
- Never commit `.env`, `data/uploads/`, build output (`backend/target/`, `frontend/dist/`), IDE files.
- Commit only after the ticket's checks pass (see §8 and [ai-workflow-rules.md](ai-workflow-rules.md#7-validation-before-commit)).
- No force-push to `main`.

## 8. Testing

### 8.1 Approach
- Unit tests (JUnit 6 + AssertJ + Mockito) for domain rules: state machine, validation, calculations. No Spring context.
- Integration tests (`@SpringBootTest` + MockMvc/`MockMvcTester` + **Testcontainers PostgreSQL**, not H2 — concurrency and partial indexes must behave like production) for every endpoint's happy path and its main authorization and state failures.
- One shared base class `AbstractIntegrationTest` starting one PostgreSQL container (`@ServiceConnection`) and helper methods to create users/claims and obtain tokens.
- Frontend tests optional (Vitest) for helpers like `formatMoney` and `parseProblem`; the main frontend check is the manual demo script (ticket 036).
- Commands: `./mvnw verify` (backend), `npm run build` and `npm run lint` (frontend).

### 8.2 Mandatory tests (CONFIRMED, owner) — must all exist and pass

| # | Behaviour | Planned test (class.method) | Ticket |
|---|---|---|---|
| 1 | Claimant cannot access another claimant's claim | `ClaimAccessIT.claimantCannotReadAnotherClaimantsClaim` | 012 |
| 2 | Officer cannot process another officer's claim | `ClaimAssessmentIT.officerCannotProcessAnotherOfficersClaim` | 020 |
| 3 | Officer sees the shared queue | `AssignmentQueueIT.officerSeesSharedPendingQueue` | 014 |
| 4 | Two officers cannot pick up the same claim | `ConcurrentPickupIT.onlyOneOfTwoConcurrentPickupsSucceeds` | 015 |
| 5 | Manager can approve/reject any claim | `ManagerDecisionIT.managerCanApproveAndRejectAnyClaim` | 020 |
| 6 | Officer releases own claim with reason | `ReleaseClaimIT.officerReleasesOwnClaimWithReason` | 016 |
| 7 | Released claim returns to PENDING_ASSIGNMENT | `ReleaseClaimIT.releasedClaimReturnsToPendingAssignment` | 016 |
| 8 | Claimant withdraws a pending claim | `WithdrawClaimIT.claimantWithdrawsPendingClaim` | 013 |
| 9 | Claimant cannot withdraw an assigned claim | `WithdrawClaimIT.claimantCannotWithdrawAssignedClaim` | 013 |
| 10 | Invalid transitions are rejected | `ClaimStateMachineTest` (all pairs) + `InvalidTransitionIT` | 010, 020 |
| 11 | Audit records are created | `AuditTrailIT` | 009, 035 |
| 12 | Settlement recorded correctly | `SettlementIT.settlementAmountRecordedCorrectly` | 021 |

Ticket 035 checks that all 12 exist and pass and fills any gaps.

## 9. Definition of Done (per ticket)
1. Acceptance criteria in the ticket and linked spec are met.
2. Tests written (test-first where practical) and passing; backend `./mvnw verify` green; frontend `npm run build` green.
3. No new warnings ignored without a note; no secrets added.
4. Spec / architecture / ADR updated if behaviour or a decision changed.
5. [progress-tracker.md](progress-tracker.md) and, if AI output was challenged or overridden, [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md) updated.
6. Committed with a Conventional Commit message referencing the ticket.
