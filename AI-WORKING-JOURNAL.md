# AI Working Journal

> Required by the assessment brief: "a running log … of what you asked the AI, what you accepted, what you challenged, and what you overrode, with brief reasoning. Does not need to be polished."
>
> Rules: facts only; newest entry at the bottom; never rewrite past entries (add a correction entry instead). Times in Asia/Kuala_Lumpur (UTC+8). See [ai-workflow-rules.md §10](ai-workflow-rules.md#10-updating-the-tracker-and-the-journal).

## Entry template

```markdown
### YYYY-MM-DD HH:MM — <short title>
- **Tool / agent:** <which AI tool>
- **Asked:** <what I asked the AI to do>
- **AI proposed / produced:** <short summary>
- **Accepted:** <what I kept, and why>
- **Challenged:** <what I questioned; what the answer was>
- **Overrode:** <what I changed or rejected, and why>
- **Links:** <ticket / commit / ADR>
```

---

## Entries

### 2026-11-29 — Planning phase: documentation foundation requested
- **Tool / agent:** Grok Bot (research and documentation assistant)
- **Asked:** Build the documentation and planning foundation for the claims platform from my master implementation prompt, without needing my input, so another AI coding tool can build the app later without our chat history.
- **AI proposed / produced:** Core docs (project overview, architecture, AI workflow rules, code standards, progress tracker), README, `.env.example`, 12 ADRs, 9 feature specs, 36 tickets and `tickets/issues.json`.
- **Accepted:** Pending my review of the documents.
- **Challenged:** —
- **Overrode:** —
- **Links:** all files in this commit

### 2026-11-29 — Scope correction: docs first, no application code
- **Tool / agent:** Grok Bot
- **Asked:** After the AI said it would start building the app, I corrected it: its task is only the foundation (docs, decisions, specs, tickets), not app code; and no cloud coding agent — research and docs only.
- **AI proposed / produced:** Switched to documentation only. No `pom.xml`, `package.json` or source folders were created.
- **Accepted:** Docs-first scope.
- **Overrode:** The AI's initial plan to implement the application in this phase.
- **Links:** [ai-workflow-rules.md](ai-workflow-rules.md)

### 2026-11-29 — Brief vs my spec: Angular → React
- **Tool / agent:** Grok Bot
- **Asked:** Compare my spec with the original brief.
- **AI proposed / produced:** Pointed out that the brief prefers Angular for the frontend while my spec uses React; recommended keeping my choice and documenting the reasoning because the panel will ask.
- **Accepted:** Keep React (my confirmed stack); one application with three role layouts keeps the brief's "same application" requirement.
- **Overrode:** The brief's *preferred* framework (Angular). Reason: "preferred", not required; I can defend React line by line within the time cap.
- **Links:** [ADR-0006](architecture-decisions/ADR-0006-react-instead-of-angular.md)

### 2026-11-29 — Brief vs my spec: Kafka scoped out
- **Tool / agent:** Grok Bot
- **Asked:** (same comparison)
- **AI proposed / produced:** Pointed out the brief prefers REST **and** Kafka and asks me to decide what uses which. Wrote the reasoning for REST only: one deployable, no independent consumers in scope, atomic pickup and audit need synchronous transactions; listed which events would move to Kafka later with an outbox.
- **Accepted:** REST only; optional `@Async` for non-critical notifications; status freshness via polling.
- **Overrode:** The brief's preferred use of Kafka. Reason: cost in a 5-hour build outweighs the benefit; I must be ready to explain this in the walkthrough.
- **Links:** [ADR-0007](architecture-decisions/ADR-0007-rest-only-no-kafka.md)

### 2026-11-29 — Brief requires an AI working journal
- **Tool / agent:** Grok Bot
- **AI proposed / produced:** Noted that the brief requires this journal as a deliverable (my spec did not list it) and created this file.
- **Accepted:** Yes.

### 2026-11-29 — Version research changed planning assumptions
- **Tool / agent:** Grok Bot
- **AI proposed / produced:** Planning had assumed Spring Boot 3.x / Spring Security 6 / React Router 7. Checking official sources showed Spring Boot 3.5 open-source support ended on 2026-06-30 and start.spring.io only offers Boot 4.x, which brings Spring Security 7 and Jackson 3; React Router's current major is 8. Proposed Spring Boot 4.1.x, Java 21, PostgreSQL 17, React Router 8 (data mode).
- **Accepted:** Pending my review (PROPOSED in ADR-0002).
- **Challenged:** —
- **Links:** [ADR-0002](architecture-decisions/ADR-0002-technology-baseline-and-versions.md)

### 2026-11-29 — Docs made tool-neutral
- **Tool / agent:** Grok Bot
- **Asked:** Drop instructions specific to one coding tool; write the docs for "the implementing AI coding agent" in general.
- **AI proposed / produced:** No tool-specific rules files or handoff sections were added; the read order lives in README and ai-workflow-rules.
- **Accepted:** Yes.

<!-- Implementation-phase entries go below this line. -->

### 2026-11-29 17:01 — Implementation phase started (full autonomous authority)
- **Tool / agent:** Antigravity (Gemini 4 Neon)
- **Asked:** Follow the project guidelines and build the entire Claims Management Platform from start to finish autonomously without interaction, with permission to install missing toolchain dependencies locally.
- **AI proposed / produced:** Switched Docker context from `desktop-linux` to `default` (where `docker.service` is active), began installing Eclipse Temurin Java 21 LTS to `~/.local/jdks/temurin-21`, and completed Ticket 001 (`.gitignore`, `docker-compose.yml`, `backend/` and `frontend/` folders, local `.env` using port 5433 because host PostgreSQL already binds 5432; verified `claims-postgres` healthy).
- **Accepted:** Owner-confirmed working defaults (OQ-01–OQ-14) and ADRs followed without deviation.
- **Challenged:** —
- **Overrode:** —
- **Links:** [001](tickets/001-repo-skeleton-and-docker-compose-postgresql.md), [progress-tracker.md](progress-tracker.md)

### 2026-11-29 17:38 — Phase 2A backend core (Spring Security 7.1 JWT nuances & BCrypt 72-byte UTF-8 check)
- **Tool / agent:** Antigravity
- **Asked:** Implement Tickets 007, 009, 008, and 010 in dependency order with full unit and Testcontainers PostgreSQL integration coverage.
- **AI proposed / produced:** HS256 JWT resource server with RFC 9457 401/403 handlers (`SecurityConfig`), append-only mandatory-tx `AuditService` (`Propagation.MANDATORY`), `UserService` boundary + `/api/auth/{register,login,me}` with custom `@MaxUtf8Bytes(72)` Bean Validation constraint, and role-aware `ClaimTransition`/`Claim` state machine + `AllowedActionsCalculator` + `ClaimLifecycleService`.
- **Accepted:** All ADR-0004, ADR-0011, ADR-0012, and OQ-01/02/03 defaults preserved.
- **Challenged:** Observed two Spring Security 7.1 specifics during verification: (1) `JwtGrantedAuthoritiesConverter` appends `FACTOR_BEARER` alongside `ROLE_*` authorities, and (2) `Jwt.getIssuer()` attempts URL conversion so non-URL issuer `"claims-platform"` must be read via `getClaimAsString("iss")` (while `JwtValidators.createDefaultWithIssuer("claims-platform")` validates it directly). Also enforced UTF-8 byte length (not UTF-16 char count) for the 72-byte BCrypt password ceiling and trimmed `RegisterRequest`/`LoginRequest` emails in record compact constructors before `@Email` validation.
- **Overrode:** —
- **Links:** [007](tickets/007-security-configuration-jwt-resource-server-bcrypt-cors.md), [009](tickets/009-audit-module.md), [008](tickets/008-auth-endpoints-register-login-me.md), [010](tickets/010-claim-domain-and-state-machine.md)

### 2026-11-29 19:16 — Phase 4 contract alignment & dev-only OpenAPI (`springdoc` 3.2.1)
- **Tool / agent:** Antigravity
- **Asked:** Audit all frontend↔backend contracts across all 9 modules, enforce consistent 409 conflict refresh and 403/404 detail page handling, and add optional dev-only OpenAPI documentation.
- **AI proposed / produced:** Verified 100% alignment of URLs, HTTP methods, query params, request/response DTO fields, enums, and all 17 error codes across backend and frontend; updated `feature-specs/README.md` (`ClaimDetailResponse` example fields) and `feature-specs/reporting-and-liability-exposure.md` (`market`/`claimType` query params) to eliminate doc drift; added `isConflictError`/`isForbiddenOrNotFoundError` helpers and 409 refresh `onError` handlers to all claim/assignment/document/decision mutation hooks; added 403 handling alongside 404 on claimant and manager detail pages and skipped futile TanStack Query retries on 4xx responses; fixed `formatDate` to format date-only ISO `LocalDate` strings in UTC; added `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1` disabled by default and enabled only under `dev` profile (`application.yml`, `OpenApiConfig`, dev-gated `SecurityConfig`) with `OpenApiDevIT` and non-dev `SecurityConfigIT` verification.
- **Accepted:** All changes verified by `./mvnw verify` (352 passing) and `npm run build && npm run lint`.
- **Challenged:** During initial verification, `OpenApiDevIT` (`@ActiveProfiles({"test", "dev"})`) inadvertently triggered `StaffSeeder` using `.env` values imported by base `application.yml`, leaving `officer1@example.test` in the shared Testcontainers DB and failing `SettlementIT`. Resolved by blanking `app.seed.*` properties in `OpenApiDevIT`'s `@TestPropertySource` so the OpenAPI test stays strictly isolated from local `.env` state.
- **Overrode:** —
- **Links:** [033](tickets/033-contract-alignment-and-optional-openapi.md), [progress-tracker.md](progress-tracker.md)

### 2026-11-29 19:29 — Phase 5 verification, DemoDataSeeder & live full-stack check
- **Tool / agent:** Antigravity (Gemini 4 Neon) + live browser verifier subagent
- **Asked:** Complete Tickets 035–036: audit all 12 mandatory tests from a clean build, resolve `DemoDataSeeder` (`TODO(#036)`), run the full local stack end-to-end (PostgreSQL 17, Spring Boot 4.1.3, Vite 8), and finalize the demo script and repository documentation.
- **AI proposed / produced:** Verified all 12 mandatory tests 1:1 against `code-standards.md §8.2` via `./mvnw clean verify` (352/352 passing); implemented idempotent `@Profile("dev") @Order(2) DemoDataSeeder` (creating 6 demo claims across statuses through real domain services when `APP_SEED_DEMO_DATA=true`, verified in `StaffSeederIT`); wrote [docs/demo-script.md](docs/demo-script.md) and updated [README.md](README.md) & [progress-tracker.md](progress-tracker.md); booted PostgreSQL 17 + Spring Boot 4.1.3 + Vite 8 from a fresh volume and executed both a live HTTP E2E smoke test through the Vite `/api` proxy (confirming live `[200, 409]` concurrent pickup, PDF upload/download with `nosniff`, OQ-10 timeline masking, Swagger UI, and live per-currency liability/team reports) and a live browser walkthrough across Login, Claimant, Officer, and Manager portals (0 console errors, 0 network 500s).
- **Accepted:** All 36 tickets complete within ~2.5 h of the 5 h cap with zero scope cuts.
- **Challenged:** Live browser verification caught two small UI polish issues: (1) `InformationRequestsSection` in `mode="history-only"` displayed `"No additional information has been requested for this claim"` beneath an active open request because it checked `showOpenActionCard` instead of `activeOpenRequest !== null`, and (2) the Manager claims search placeholder clipped slightly at `1280x800`. Fixed both and re-verified `npm run build && npm run lint`.
- **Overrode:** —
- **Links:** [035](tickets/035-mandatory-test-suite-check.md), [036](tickets/036-demo-script-local-run-check-and-final-docs.md), [docs/demo-script.md](docs/demo-script.md), [README.md](README.md)
