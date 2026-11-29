# Progress Tracker

> Update after every ticket (see [ai-workflow-rules.md §10](ai-workflow-rules.md#10-updating-the-tracker-and-the-journal)). Times in Asia/Kuala_Lumpur (UTC+8).

**Last updated:** 2026-11-29 19:16 UTC+8 — Ticket 033 complete (full frontend↔backend contract audit across all 9 modules, consistent 409 conflict refresh in all mutation hooks, 403/404 `ErrorState` on all detail pages, UTC date-only `formatDate` fix, spec alignment, and dev-only OpenAPI via `springdoc-openapi-starter-webmvc-ui:3.2.1`; `./mvnw verify` 280+72=352 passing, `npm run build && npm run lint` green).

## Overall status

| Item | Status |
|---|---|
| Documentation foundation (5 core docs, README, journal, .env.example) | ✅ Done (2026-11-29) |
| Architecture decisions (ADR-0001 … ADR-0012) | ✅ Done |
| Feature specs (9) | ✅ Done |
| Implementation tickets (36) + `tickets/issues.json` | ✅ Written |
| GitHub issues created in `hazrulgithub11/claims-management-system` | ⏳ Not yet — owner to run the command in [tickets/README.md](tickets/README.md) |
| Application code | 🔄 In progress (Phase 4 — Integration) |

**Current milestone:** Phase 4 — Integration. **Next ticket:** [034](tickets/034-freshness-and-cache-invalidation.md).

**Build time used (assessment clock):** Started 2026-11-29 17:01 UTC+8 (~0.4 h of 5 h cap).

## Phases

| Phase | Goal | Tickets | Status |
|---|---|---|---|
| 1 — Foundation | Repo skeleton, PostgreSQL via Docker Compose, backend + frontend scaffolds, schema migration, seed, error handling | 001–006 | ✅ Done |
| 2 — Backend core | Security, auth, audit, lifecycle, all claim endpoints, reporting | 007–024 | ✅ Done |
| 3 — Frontend core | Auth UI, three role layouts, all role pages | 025–032 | ✅ Done |
| 4 — Integration | Contract alignment, optional OpenAPI, freshness/cache invalidation | 033–034 | 🔄 In progress |
| 5 — Verification | 12 mandatory tests confirmed, demo script, docs final pass | 035–036 | ⏳ Not started |

Suggested time budget (PROPOSED): Phase 1 ≈ 35 min · Phase 2 ≈ 110 min · Phase 3 ≈ 75 min · Phase 4 ≈ 20 min · Phase 5 ≈ 30 min → ≈ 4.5 h, leaving buffer under the 5 h cap. If behind schedule, cut in this order: ticket 033 OpenAPI → 032 charts (show tables only) → officer "Team" page → 028 document linking in info responses. Never cut the 12 mandatory tests.

## Ticket checklist

Status keys: ⏳ todo · 🔄 in progress · ✅ done · ✂️ cut (reason in notes)

| # | Ticket | Status | Notes |
|---|---|---|---|
| 001 | Repo skeleton and Docker Compose PostgreSQL | ✅ | `postgres:17-alpine` healthy (`POSTGRES_PORT=5433` in local `.env` as host Postgres occupies 5432) |
| 002 | Backend scaffold (Spring Boot 4.1, Java 21) | ✅ | Boot 4.1.3, Java 21, modular packages, `AppProperties`, `AbstractIntegrationTest` (`postgres:17-alpine`); `./mvnw verify` green |
| 003 | Flyway baseline schema | ✅ | `V1__init_schema.sql` (7 tables + `claim_reference_seq`, partial unique indexes, CHECK constraints), 7 JPA entities, `SchemaConstraintsIT` (5 tests) passing with `ddl-auto=validate` |
| 004 | Dev seeder for staff accounts | ✅ | `UserRepository`, `PasswordEncoderConfig` (BCrypt 10), `StaffSeeder` (`@Profile("dev")`); `StaffSeederTest` (2) + `StaffSeederIT` (1) green; idempotent & skips empty passwords |
| 005 | Global error handling and API conventions | ✅ | `PageResponse<T>`, `ProblemDetailFactory`, domain exceptions (`ApiException` hierarchy), `GlobalExceptionHandler`; `GlobalExceptionHandlerTest` (9) + `ProblemDetailFactoryTest` (2) + `PageResponseTest` (2) green |
| 006 | Frontend scaffold (Vite, Tailwind 4, shadcn/ui, router, query) | ✅ | React 19, Vite 8, TS 7, Tailwind 4, shadcn/ui (base-nova), React Router 8, TanStack Query 5; build+lint green |
| 007 | Security configuration (JWT resource server, BCrypt, CORS) | ✅ | `SecurityConfig` (HS256 resource server, fail-fast ≥32B secret, `roles`→`ROLE_*`, URL rules, CORS, RFC 9457 401/403 handlers), `JwtTokenService`, `CurrentUser`/`CurrentUserProvider`; `JwtSecurityTest` (4) + `SecurityConfigIT` (6) green |
| 008 | Auth endpoints (register, login, me) | ✅ | `UserService` boundary, `AuthController`/`AuthService`, DTOs + `@MaxUtf8Bytes(72)`, `AbstractIntegrationTest` auth helpers; `AuthValidationTest` (3) + `AuthEndpointsIT` (7 covering AC 1–8) green |
| 009 | Audit module | ✅ | `AuditAction` (12 spec actions), append-only `AuditLogRepository` (`Repository<AuditLog, Long>`), `AuditService` (`@Transactional(MANDATORY)` + `findForClaim`); `AuditModuleIT` (4) proving jsonb persistence, rollback atomicity, mandatory tx & no delete/update methods |
| 010 | Claim domain and state machine | ✅ | `ClaimStatus` helpers, role-aware `ClaimTransition` (incl. OQ-01 manager override), `Claim` domain mutation methods, `AllowedActionsCalculator`, `ClaimRepository` (sequence + atomic conditional updates), `ClaimLifecycleService`; `ClaimStateMachineTest` (228) + `AllowedActionsCalculatorTest` (4) + `ClaimLifecycleServiceIT` (1) green |
| 011 | Submit claim + markets config | ✅ | `MarketsConfigController` (`GET /api/config/markets`), `ClaimController`/`ClaimService` (`POST /api/claims`), `ClaimReferenceGenerator`, `ClaimResponseMapper` (OQ-10 masking + `allowedActions`), field-level `BadRequestException`; `ClaimReferenceGeneratorTest` (2) + `CreateClaimRequestValidationTest` (2) + `ClaimResponseMapperTest` (1) + `ClaimSubmissionIT` (5) green |
| 012 | List and view claims (role-scoped) | ✅ | `GET /api/claims` (role scoping, `status`/`type`/`market`/`q`/`officerId`/`scope` filters, whitelisted `sort`, `size` cap 100, `PageResponse<ClaimSummaryResponse>`) + `GET /api/claims/{id}` (claimant non-owner 404, officer non-assigned/non-queue 403 `CLAIM_NOT_ASSIGNED_TO_YOU`, manager all); `ClaimServicePaginationAndSortTest` (2) + `ClaimAccessIT` (4, incl. Mandatory Test #1) green |
| 013 | Withdraw claim | ✅ | `POST /api/claims/{id}/withdraw` (`WithdrawClaimRequest` reason 5–1000 chars, atomic conditional withdraw on `claimant_id` + `PENDING_ASSIGNMENT`, sets `withdrawal_reason`/`withdrawn_at`, audit `CLAIM_WITHDRAWN`); `WithdrawClaimIT` (4, incl. Mandatory Tests #8 & #9) green |
| 014 | Shared queue | ✅ | `GET /api/assignments/queue` (`AssignmentController`/`AssignmentService` delegating to `ClaimService.listPendingQueue`, `PENDING_ASSIGNMENT` only, oldest-first `createdAt ASC`, `type`/`market` filters, pagination); `AssignmentQueueIT` (2, incl. Mandatory Test #3) green |
| 015 | Atomic pickup | ✅ | `ClaimAssignmentRepository`, `POST /api/claims/{id}/assign` (ADR-0005 conditional UPDATE via `ClaimLifecycleService.pickUpAtomically`, `ACTIVE` assignment row + partial-index 409 fallback, same-tx `CLAIM_ASSIGNED` audit); `AssignmentServiceTest` (1) + `ConcurrentPickupIT` (2, incl. Mandatory Test #4 with 2 threads + `CountDownLatch`) green |
| 016 | Release claim | ✅ | `POST /api/claims/{id}/release` (`ReleaseClaimRequest` reason 5–1000 chars, officer-own + `UNDER_REVIEW` only per OQ-03, returns to `PENDING_ASSIGNMENT` with null officer, marks assignment `RELEASED` with reason/timestamp, audit `CLAIM_RELEASED`); `ClaimAssignmentTest` (2) + `ReleaseClaimIT` (3, incl. Mandatory Tests #6 & #7) green |
| 017 | Manager reassign + officers list + assignment history | ✅ | `POST /api/claims/{id}/reassign` (conditional update on expected officer, `INVALID_REASSIGNMENT_TARGET` 400, flush `REASSIGNED` before new `ACTIVE`, audit `CLAIM_REASSIGNED`), `GET /api/users/officers` (`UserController` + batch active counts), `GET /api/claims/{id}/assignments` (newest-first, role-scoped); `ReassignAndHistoryIT` (3) green |
| 018 | Documents upload / list / download | ✅ | `DocumentStorage` + `LocalDiskDocumentStorage` (`<claimId>/<uuid>.<ext>`, startup dir check, path-traversal guard, rollback cleanup), `DocumentFileValidator` (10 MB, PDF/JPEG/PNG MIME + ext + magic bytes, filename sanitiser), `ClaimDocumentRepository`, `DocumentService`, `DocumentController` (`POST/GET /api/claims/{id}/documents`, streamed `GET .../content` with `nosniff`); `DocumentFileValidatorTest` (4) + `LocalDiskDocumentStorageTest` (3) + `DocumentServiceTest` (1) + `DocumentManagementIT` (3) green |
| 019 | Request and respond to information | ✅ | `ClaimInformationRequestRepository`, `InformationRequestService`, `InformationRequestController` (`POST /request-information`, `POST /respond-information` with optional `documentIds` linking, `GET /information-requests` with OQ-10 masking), `ClaimResponseMapper` populated `openInformationRequest`, `ClaimLifecycleService.closeOpenInformationRequestIfPresent`; `ClaimResponseMapperTest` (2) + `InformationRequestIT` (2) green |
| 020 | Approve and reject | ✅ | `ClaimDecisionRepository`, `ClaimDecisionQueryService`, `DecisionService`, `DecisionController` (`POST /approve`, `POST /reject`), `AssignmentService.completeActiveAssignment`, `ClaimDetailResponse.decision` (OQ-10 `decidedBy` omitted for claimants), OQ-01 manager override closing open info requests; `ClaimAssessmentIT` (3, incl. Mandatory Test #2), `ManagerDecisionIT` (2, incl. Mandatory Test #5 & concurrent race), `InvalidTransitionIT` (1, Mandatory Test #10 API part) green |
| 021 | Settle | ✅ | `POST /api/claims/{id}/settle` (assigned officer, `APPROVED` only, optional `SettleClaimRequest` note), marks `SETTLED` with `settledAt`/`settledBy`, preserves approved `settlementAmount` (OQ-02), marks active assignment `COMPLETED`, writes `CLAIM_SETTLED` audit row, manager → 403; `SettlementIT` (2, incl. Mandatory Test #12) green |
| 022 | Management dashboard and workload | ✅ | `ManagementQueryRepository` (parameterised SQL aggregates), `ManagementService` (`@Transactional(readOnly = true)`), `ManagementController` (`GET /api/management/dashboard` MANAGER-only with all 7 statuses + `countsByType` + `oldestPendingSubmittedAt` + `liabilitySummary`; `GET /api/management/workload` MANAGER/OFFICER read-only with active officers including zero-claim officers); `ManagementDashboardIT` (3) green |
| 023 | Performance and liability exposure | ✅ | `LiabilityGroupBy`, `PerformanceMetricsCalculator` (inclusive UTC date bounds + null-safe 1-decimal `HALF_UP` hours), `GET /api/management/liability-exposure` (MANAGER-only, per-currency OQ-06/OQ-14 totals reusing dashboard query, `groupBy=none|market|claimType`, optional `market`/`claimType` filters, REJECTED/WITHDRAWN excluded), `GET /api/management/performance` (MANAGER/OFFICER read-only, `from`/`to` range validation, actual decision makers, releases, first-assignment handling & time-to-decision hours); `PerformanceMetricsCalculatorTest` (4) + `ReportingAndLiabilityIT` (3) green |
| 024 | Claim timeline | ✅ | `ClaimTimelineController` (`GET /api/claims/{id}/timeline`), `ClaimTimelineService`, `ClaimTimelineMapper` (chronological CLAIM audit events, backend-built summaries, strict OQ-10 claimant masking hiding `CLAIM_REASSIGNED`, staff names/IDs & internal release/reassign reasons), `TimelineEventResponse`/`TimelineActorResponse`; `ClaimTimelineMapperTest` (2) + `AuditTrailIT` (2, Mandatory Test #11 covering all 12 audit actions, failed-action zero-row atomicity & role-scoped timeline) green |
| 025 | Frontend auth (context, login, register, guards) | ✅ | `features/auth/` (`AuthProvider`, `authContext`, `authStorage`, `api`, `schemas`, `RequireAuth`/`RequireRole`/`RedirectHome`, `LoginPage`, `RegisterPage`), Axios Bearer + 401 cache-clear/toast, auto-login after register; `npm run build` + `npm run lint` green (manual E2E flow check deferred to Ticket 036 demo run) |
| 026 | Role layouts and navigation | ✅ | Shared components (`StatusBadge` + `claimStatus`, `PageHeader`, `EmptyState`, `ErrorState`, `Money`, `ConfirmDialog` with required/optional reason validation, `PaginationControls`), `AppShell` + `ClaimantLayout`/`OfficerLayout`/`ManagerLayout` with responsive sidebar/mobile drawer & user menu, nested role route trees in `router.tsx`; `npm run build` + `npm run lint` green |
| 027 | Claimant overview, list, submit | ✅ | `features/claims/` (`types`, `api` with `URLSearchParams` repeatable status serialization, `queries` with `claimKeys`, `schemas` matching backend limits), `features/documents/` (`types`, `validation`, `api`), `ClaimantOverviewPage` (KPI cards, Action Needed banner, recent claims), `ClaimantClaimsPage` (status/type/market/sort filters, pagination), `SubmitClaimPage` (markets config + auto-currency badge, UTC date validation, optional post-creation document uploads); `npm run build` + `npm run lint` green |
| 028 | Claimant claim detail (timeline, documents, info response, withdraw) | ✅ | `features/documents/` (`queries`, `DocumentList` with Axios blob download + JSON error-blob decoding, `DocumentUploadCard` gated by `UPLOAD_DOCUMENT`), `features/claims/components/` (`ClaimHeaderCard` respecting OQ-10, `ClaimTimeline`, `InformationRequestsSection` with open-request reply + upload/link `documentIds`), `ClaimantClaimDetailPage` (404 handling, `WITHDRAW`-gated `ConfirmDialog`, full query invalidation); `npm run build` + `npm run lint` green |
| 029 | Officer queue and my claims | ✅ | `features/assignments/` (`types`, `api`, `queries` with `assignmentKeys` + cross-module invalidation, `AssignmentHistorySection`), `OfficerOverviewPage`, `OfficerQueuePage` (FIFO queue, type/market filters, atomic pickup with 409 `CLAIM_ALREADY_ASSIGNED` toast & immediate refresh), `OfficerMyClaimsPage` (status tabs, type/market/sort filters, pagination); `npm run build` + `npm run lint` green |
| 030 | Officer assessment page | ✅ | `features/decisions/` (`types`, `schemas`, `api`, `queries` with full cross-module invalidation, reusable `ApproveClaimDialog`, `RejectClaimDialog`, `SettleClaimDialog`), `RequestInformationDialog`, `ReleaseClaimDialog`, `OfficerAssessmentPage` (`allowedActions`-driven toolbar, read-only documents download, info requests, assignment history, timeline, 403/404 handling); `npm run build` + `npm run lint` green |
| 031 | Manager claims search and claim actions | ✅ | `ReassignClaimDialog` (`/api/users/officers` dropdown with active claim counts, excludes current officer, mandatory 5–1000 char reason), `ManagerClaimsPage` (debounced search `q`, status/type/market/officer/sort filters, URL param sync, pagination), `ManagerClaimDetailPage` (`allowedActions`-gated Reassign/Approve/Reject with `INFORMATION_REQUESTED` manager override notice, read-only docs, info requests, assignment history, timeline); `npm run build` + `npm run lint` green |
| 032 | Manager and team reports pages | ✅ | `features/management/` (`types`, `api`, `queries` with 30s auto-refresh, `formatters` with null-safe hours & queue ageing), reusable `TeamWorkloadView` & `TeamPerformanceView` (UTC date range filter with validation, null averages shown as `—`), `ManagerDashboardPage`, `ManagerWorkloadPage`, `ManagerPerformancePage`, `ManagerLiabilityPage` (strictly per-currency totals + `groupBy=none|market|claimType` breakdown), `OfficerTeamPage` (read-only Workload & Performance tabs per OQ-04); removed `ComingSoonPage`; `npm run build` + `npm run lint` green |
| 033 | Contract alignment + optional OpenAPI | ✅ | Audited all 9 modules (controllers/DTOs ↔ `types.ts`/`api.ts`/specs); aligned `feature-specs/README.md` & `reporting-and-liability-exposure.md`; added `isConflictError`/`isForbiddenOrNotFoundError` helpers & 409 conflict refresh `onError` across all mutation hooks + 403/404 `ErrorState` across all 3 detail pages + 4xx no-retry + UTC date-only `formatDate` fix; added dev-only `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1`, `OpenApiConfig` (`@Profile("dev")`), dev-gated `SecurityConfig`, `OpenApiDevIT` (2) + `SecurityConfigIT` non-dev test (1); `./mvnw verify` (352) + `npm run build && npm run lint` green |
| 034 | Freshness and cache invalidation | ⏳ | |
| 035 | Mandatory test suite check | ⏳ | |
| 036 | Demo script, run check, final docs | ⏳ | |

## Completed tasks
- 2026-11-29 — Planning: read original brief and owner's implementation spec; researched versions against official sources; wrote core docs, 12 ADRs, 9 feature specs, 36 tickets, issues.json.
- 2026-11-29 — Phase 1 Foundation (Tickets 001–006): Docker Compose PG 17, Spring Boot 4.1.3 / Java 21 backend scaffold, Vite 8 / React 19 / Tailwind 4 / shadcn/ui frontend scaffold, Flyway V1 schema + 7 JPA entities, dev `StaffSeeder`, RFC 9457 `GlobalExceptionHandler` + `PageResponse<T>` (backend `./mvnw verify`: 15 unit/slice + 7 integration tests passing).
- 2026-11-29 — Phase 2A Backend Core (Tickets 007, 009, 008, 010): JWT HS256 resource server + RBAC + CORS (`SecurityConfig`, `JwtTokenService`, `CurrentUser`/`CurrentUserProvider`), append-only mandatory-tx `AuditService`/`AuditLogRepository`, `UserService` boundary + `/api/auth/{register,login,me}` endpoints + `AbstractIntegrationTest` auth helpers, and `ClaimTransition`/`Claim` state machine + `AllowedActionsCalculator` + `ClaimLifecycleService` (`./mvnw verify`: 254 unit/slice + 25 integration tests passing).
- 2026-11-29 — Phase 2B Backend Core (Tickets 011–017): markets config (`GET /api/config/markets`), claim submission (`POST /api/claims`), role-scoped claim listing/detail (`GET /api/claims`, `GET /api/claims/{id}` with OQ-10 masking), atomic claim withdrawal (`POST /api/claims/{id}/withdraw`), shared queue (`GET /api/assignments/queue`), atomic pickup (`POST /api/claims/{id}/assign`), release (`POST /api/claims/{id}/release`), manager reassignment (`POST /api/claims/{id}/reassign`), active officers workload directory (`GET /api/users/officers`), and assignment history (`GET /api/claims/{id}/assignments`); Mandatory Tests #1, #3, #4, #6, #7, #8, #9 green (`./mvnw verify`: 264 unit/slice + 48 integration tests passing).
- 2026-11-29 — Phase 2C Backend Core (Tickets 018–021): local disk document storage (`DocumentStorage`/`LocalDiskDocumentStorage` + `DocumentFileValidator` magic-byte/type/size/sanitisation) & document endpoints (`POST/GET /api/claims/{id}/documents`, streamed `GET .../content`), information request/response loop (`POST /request-information`, `POST /respond-information` with document linking, `GET /information-requests` with OQ-10 masking, `ClaimDetailResponse.openInformationRequest`), claim decisions (`POST /approve`, `POST /reject` with OQ-01 manager override closing open info requests, `ClaimDetailResponse.decision` with claimant `decidedBy` omission), and claim settlement (`POST /settle`, officer-only, preserving approved `settlementAmount`); Mandatory Tests #2, #5, #10, #12 green (`./mvnw verify`: 274 unit/slice + 61 integration tests passing).
- 2026-11-29 — Phase 2D Backend Core (Tickets 022–024 — Phase 2 Complete): read-only management reporting (`ManagementQueryRepository`, `ManagementService`, `ManagementController`) for `GET /api/management/dashboard`, `GET /api/management/workload`, `GET /api/management/performance` (inclusive UTC date-range filter, first-assignment handling hours, null-safe averages), and `GET /api/management/liability-exposure` (per-currency OQ-06/OQ-14 totals & `groupBy=none|market|claimType` breakdowns excluding REJECTED/WITHDRAWN), plus role-masked claim timeline (`GET /api/claims/{id}/timeline` with OQ-10 masking) and Mandatory Test #11 (`AuditTrailIT` verifying all 12 audit actions); all 12 Mandatory Tests green (`./mvnw verify`: 280 unit/slice + 69 integration tests passing).
- 2026-11-29 — Phase 3A Frontend Core (Tickets 025–028): auth context/storage/guards/pages (`LoginPage`, `RegisterPage` with auto-login, `RequireAuth`/`RequireRole`/`RedirectHome`, Axios Bearer + 401 cache clear), shared UI components (`StatusBadge`, `PageHeader`, `EmptyState`, `ErrorState`, `Money`, `ConfirmDialog`, `PaginationControls`) and responsive role layouts (`AppShell`, `ClaimantLayout`, `OfficerLayout`, `ManagerLayout`), plus complete Claimant portal (`ClaimantOverviewPage`, `ClaimantClaimsPage`, `SubmitClaimPage`, `ClaimantClaimDetailPage`, `ClaimHeaderCard`, `ClaimTimeline`, `InformationRequestsSection`, `DocumentList`, `DocumentUploadCard`); `npm run build` (`tsc -b && vite build`) and `npm run lint` (`oxlint`) green with 0 errors and 0 warnings in authored files.
- 2026-11-29 — Phase 3B Frontend Core (Tickets 029–032 — Phase 3 Complete): Officer portal (`OfficerOverviewPage`, `OfficerQueuePage` with FIFO ordering & 409 `CLAIM_ALREADY_ASSIGNED` conflict handling, `OfficerMyClaimsPage` with status tabs & filters, `OfficerAssessmentPage` with `allowedActions`-gated Pick Up / Request Information / Approve / Reject / Settle / Release dialogs, `OfficerTeamPage` read-only Workload & Performance tabs per OQ-04), Manager portal (`ManagerDashboardPage` with status/type breakdowns, queue ageing & per-currency exposure summary, `ManagerClaimsPage` search & filters, `ManagerClaimDetailPage` with `ReassignClaimDialog` & OQ-01 override Approve/Reject notices, `ManagerWorkloadPage`, `ManagerPerformancePage` with UTC date range filter & null-safe `—` hours, `ManagerLiabilityPage` strictly per-currency totals & `groupBy=none|market|claimType`), and removal of `ComingSoonPage` (zero placeholder routes remain); `npm run build` + `npm run lint` green with 0 errors and 0 warnings in authored files.
- 2026-11-29 — Ticket 033 (Contract alignment & dev-only OpenAPI): Audited every backend controller/DTO/error code against frontend `types.ts`/`api.ts`/`schemas.ts` and feature specs; added `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1` (new dependency, enabled in `dev` profile only via `application.yml`, `OpenApiConfig`, and `SecurityConfig`), added 409 conflict cache refresh across all mutation hooks and 403/404 `ErrorState` across all three detail pages, fixed UTC parsing in `formatDate` for date-only `LocalDate` strings, aligned `feature-specs/README.md` & `reporting-and-liability-exposure.md`; verified with `OpenApiDevIT` + `SecurityConfigIT` (`./mvnw verify`: 280 unit/slice + 72 integration = 352 passing; `npm run build && npm run lint` green).

## Pending tasks (outside tickets)
- Owner: review OPEN QUESTIONs below and confirm or change defaults.
- Owner: create GitHub issues from `tickets/issues.json` (command in [tickets/README.md](tickets/README.md)).
- Owner: choose local seed passwords in `.env` (copy from `.env.example`).

## Known bugs
None.

## Testing status

| Mandatory test (see [code-standards.md §8.2](code-standards.md#82-mandatory-tests-confirmed-owner--must-all-exist-and-pass)) | Status |
|---|---|
| 1 Claimant can't access another's claim | ✅ passing (`ClaimAccessIT.claimantCannotReadAnotherClaimantsClaim`) |
| 2 Officer can't process another's claim | ✅ passing (`ClaimAssessmentIT.officerCannotProcessAnotherOfficersClaim`) |
| 3 Officer sees queue | ✅ passing (`AssignmentQueueIT.officerSeesSharedPendingQueue`) |
| 4 Concurrent pickup — one winner | ✅ passing (`ConcurrentPickupIT.onlyOneOfTwoConcurrentPickupsSucceeds`) |
| 5 Manager approves/rejects any | ✅ passing (`ManagerDecisionIT.managerCanApproveAndRejectAnyClaim`) |
| 6 Officer releases own with reason | ✅ passing (`ReleaseClaimIT.officerReleasesOwnClaimWithReason`) |
| 7 Released → PENDING_ASSIGNMENT | ✅ passing (`ReleaseClaimIT.releasedClaimReturnsToPendingAssignment`) |
| 8 Claimant withdraws pending | ✅ passing (`WithdrawClaimIT.claimantWithdrawsPendingClaim`) |
| 9 Can't withdraw assigned | ✅ passing (`WithdrawClaimIT.claimantCannotWithdrawAssignedClaim`) |
| 10 Invalid transitions rejected | ✅ passing (`ClaimStateMachineTest`: 228 unit tests + `InvalidTransitionIT`) |
| 11 Audit records created | ✅ passing (`AuditModuleIT` + `AuditTrailIT` covering all 12 audit actions, failed-action rollback & OQ-10 timeline masking) |
| 12 Settlement recorded correctly | ✅ passing (`SettlementIT.settlementAmountRecordedCorrectly`) |

## Outstanding decisions / open questions

Each has a working default so implementation can proceed. Defaults are **PROPOSED** until the owner confirms. Specs refer to these IDs.

| ID | Question | Default used | Where |
|---|---|---|---|
| OQ-01 | Can a manager approve/reject a claim that is waiting for information (`INFORMATION_REQUESTED`)? | Yes, as an override; the open request becomes CLOSED. Officers cannot. | claim-assessment |
| OQ-02 | When is the settlement amount recorded — at approval or at settlement? | At approval (required, > 0). Settle only marks SETTLED; amount unchanged. | claim-assessment |
| OQ-03 | Can an officer release a claim while it is `INFORMATION_REQUESTED`? | No — owner lifecycle only lists release from UNDER_REVIEW. Manager can reassign instead. | claim-assignment |
| OQ-04 | Brief says claims **staff** see team workload and performance; owner lists these under Manager. Do officers get access? | Officers get read-only workload + performance; dashboard and liability stay manager-only. | management-dashboard, reporting |
| OQ-05 | Which six markets? (brief does not name them) | Configurable list `APP_MARKETS` (code:currency pairs). Example values in `.env.example` are placeholders, not a claim about the real markets. | claim-submission |
| OQ-06 | Currency handling across markets? | Currency derived from market; amounts reported per currency; no FX conversion. | claim-submission, reporting |
| OQ-07 | Type-specific claim fields (e.g. vehicle registration, property address)? | None in MVP; common fields only. | claim-submission |
| OQ-08 | Document limits? | PDF/JPEG/PNG, 10 MB per file, 20 per claim. | document-management |
| OQ-09 | Team structure (one team or several)? | One team = all active officers. | assignment, dashboard |
| OQ-10 | What may claimants see about internal handling (officer names, release/reassign reasons)? | Hidden: officers shown as "Claims officer"; release/reassign reasons hidden; decisions and info requests shown. | audit-log, assessment |
| OQ-11 | Who can upload documents and in which statuses? | Claimant only, while PENDING_ASSIGNMENT / UNDER_REVIEW / INFORMATION_REQUESTED. | document-management |
| OQ-12 | Is a reason mandatory for rejection and approval? | Rejection: mandatory. Approval: optional note. | claim-assessment |
| OQ-13 | Definition of "processing time"? | Avg. first assignment → decision, and avg. submission → decision, in hours; null if no data. | reporting |
| OQ-14 | Exposure formula? | Outstanding = open estimated loss (undecided claims) + approved-not-settled amounts; per currency. | reporting |

Technical decisions taken during planning that the owner may want to review (all recorded in ADRs): Spring Boot **4.1** instead of 3.x (3.x is out of OSS support — ADR-0002); React Router **8** (ADR-0002); Flyway (ADR-0003); resource-server JWT (ADR-0004); conditional UPDATE for pickup (ADR-0005).
