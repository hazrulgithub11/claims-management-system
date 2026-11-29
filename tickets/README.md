# Implementation Tickets

Small, independently verifiable tasks, ordered by phase. Work them in order unless dependencies allow otherwise. Process: [ai-workflow-rules.md §4](../ai-workflow-rules.md#4-standard-workflow-for-each-ticket). Status lives in [progress-tracker.md](../progress-tracker.md), not here.

**Total: 36 tickets.** Labels: `phase:1`–`phase:5`, `area:<backend|frontend|infra|db|auth|security|claims|assignments|documents|decisions|management|reporting|audit|domain|api|concurrency|testing|docs|users>`, `size:S|M` (S ≈ ≤ 10 min, M ≈ 10–20 min of AI-assisted work).

## Phase 1 — Foundation

| # | Ticket | Depends on | Labels |
|---|---|---|---|
| 001 | [Repo skeleton and Docker Compose PostgreSQL](001-repo-skeleton-and-docker-compose-postgresql.md) | — | infra · S |
| 002 | [Backend scaffold (Spring Boot 4.1, Java 21, Maven)](002-backend-scaffold-spring-boot-4-1-java-21-maven.md) | 001 | backend, infra · M |
| 003 | [Flyway baseline schema](003-flyway-baseline-schema.md) | 002 | backend, db · M |
| 004 | [Dev seeder for staff accounts](004-dev-seeder-for-staff-accounts.md) | 003 | backend, auth · S |
| 005 | [Global error handling and API conventions](005-global-error-handling-and-api-conventions.md) | 002 | backend, api · S |
| 006 | [Frontend scaffold (Vite, Tailwind 4, shadcn/ui, router, TanStack Query)](006-frontend-scaffold-vite-tailwind-4-shadcn-ui-router-tanstack-query.md) | 001 | frontend, infra · M |

## Phase 2 — Backend core

| # | Ticket | Depends on | Labels |
|---|---|---|---|
| 007 | [Security configuration (JWT resource server, BCrypt, CORS)](007-security-configuration-jwt-resource-server-bcrypt-cors.md) | 002, 005 | backend, auth, security · M |
| 008 | [Auth endpoints: register, login, me](008-auth-endpoints-register-login-me.md) | 004, 007, 009 | backend, auth · S |
| 009 | [Audit module](009-audit-module.md) | 003 | backend, audit · S |
| 010 | [Claim domain and state machine](010-claim-domain-and-state-machine.md) | 003 | backend, claims, domain · S |
| 011 | [Submit claim and markets config](011-submit-claim-and-markets-config.md) | 008, 010 | backend, claims · S |
| 012 | [List and view claims (role-scoped)](012-list-and-view-claims-role-scoped.md) | 011 | backend, claims, security · S |
| 013 | [Withdraw claim](013-withdraw-claim.md) | 012 | backend, claims · S |
| 014 | [Shared queue endpoint](014-shared-queue-endpoint.md) | 012 | backend, assignments · S |
| 015 | [Atomic pickup](015-atomic-pickup.md) | 009, 010, 014 | backend, assignments, concurrency · M |
| 016 | [Release claim](016-release-claim.md) | 015 | backend, assignments · S |
| 017 | [Manager reassign, officers list and assignment history](017-manager-reassign-officers-list-and-assignment-history.md) | 015 | backend, assignments, users · S |
| 018 | [Documents: upload, list, download](018-documents-upload-list-download.md) | 012, 009 | backend, documents · M |
| 019 | [Request and respond to information](019-request-and-respond-to-information.md) | 015, 018 | backend, claims · S |
| 020 | [Approve and reject](020-approve-and-reject.md) | 019 | backend, decisions · M |
| 021 | [Settle](021-settle.md) | 020 | backend, decisions · S |
| 022 | [Management dashboard and workload](022-management-dashboard-and-workload.md) | 020 | backend, management, reporting · S |
| 023 | [Performance and liability exposure](023-performance-and-liability-exposure.md) | 021, 022 | backend, management, reporting · M |
| 024 | [Claim timeline](024-claim-timeline.md) | 021, 018, 013, 017 | backend, audit, claims · S |

## Phase 3 — Frontend core

| # | Ticket | Depends on | Labels |
|---|---|---|---|
| 025 | [Frontend auth: context, login, register, guards](025-frontend-auth-context-login-register-guards.md) | 006, 008 | frontend, auth · S |
| 026 | [Role layouts and navigation](026-role-layouts-and-navigation.md) | 025 | frontend · S |
| 027 | [Claimant: overview, my claims, submit claim](027-claimant-overview-my-claims-submit-claim.md) | 026, 011, 012 | frontend, claims · S |
| 028 | [Claimant: claim detail (timeline, documents, info response, withdraw)](028-claimant-claim-detail-timeline-documents-info-response-withdraw.md) | 027, 013, 018, 019, 024 | frontend, claims, documents · M |
| 029 | [Officer: queue and my claims](029-officer-queue-and-my-claims.md) | 026, 014, 015, 012 | frontend, assignments · S |
| 030 | [Officer: assessment page](030-officer-assessment-page.md) | 029, 016, 019, 020, 021, 024 | frontend, claims, decisions · M |
| 031 | [Manager: claims search and claim actions](031-manager-claims-search-and-claim-actions.md) | 026, 017, 020, 022 | frontend, management, decisions · S |
| 032 | [Manager and team reports pages](032-manager-and-team-reports-pages.md) | 031, 023 | frontend, management, reporting · S |

## Phase 4 — Integration

| # | Ticket | Depends on | Labels |
|---|---|---|---|
| 033 | [Contract alignment and optional OpenAPI](033-contract-alignment-and-optional-openapi.md) | 032 | backend, frontend, api · S |
| 034 | [Freshness and cache invalidation](034-freshness-and-cache-invalidation.md) | 033 | frontend · S |

## Phase 5 — Verification

| # | Ticket | Depends on | Labels |
|---|---|---|---|
| 035 | [Mandatory test suite check](035-mandatory-test-suite-check.md) | 024 | backend, testing · S |
| 036 | [Demo script, local run check and final docs](036-demo-script-local-run-check-and-final-docs.md) | 034, 035 | docs, testing · S |

## Ticket template

```markdown
# NNN — <title>

- **Phase:** N
- **Labels:** `phase:N`, `area:…`, `size:S|M`
- **Depends on:** NNN, …
- **Spec / design:** feature-specs/<spec>.md; ADR links

## Goal
One or two sentences.

## Acceptance criteria
- [ ] Testable statement (refer to spec AC numbers)

## Done when
- [ ] ACs covered by tests or recorded manual check
- [ ] Definition of Done met; tracker updated; commit references ticket
```

## Creating GitHub issues (owner action)

`issues.json` contains every ticket as `{title, body, labels}`. Issues are **not** created automatically. Target repository (CONFIRMED by owner): `hazrulgithub11/claims-management-system`. With the GitHub CLI logged in, the owner can run from the repo root:

```bash
# 1. create labels once (ignore 'already exists' errors)
jq -r '.[].labels[]' tickets/issues.json | sort -u | while read -r l; do gh label create "$l" --repo hazrulgithub11/claims-management-system 2>/dev/null || true; done

# 2. create issues in order (labels comma-separated)
jq -c '.[]' tickets/issues.json | while read -r i; do
  title=$(jq -r .title <<<"$i")
  body=$(jq -r .body <<<"$i")
  labels=$(jq -r '.labels | join(",")' <<<"$i")
  gh issue create --repo hazrulgithub11/claims-management-system --title "$title" --body "$body" --label "$labels"
done
```

After creation, note the issue numbers in the ticket files or tracker and reference them in commits.
