# Code standards

Conventions for the future Spring Boot + React codebase. No application code exists yet — these rules bind implementers.

## General

- Prefer clarity over cleverness; assessment reviewers will probe anything you cannot defend.
- No Chubb branding, logos, copy, or proprietary assets (**CONFIRMED**).
- Do not commit secrets. Use env vars listed in `.env.example`.
- One concern per commit; messages explain **why**.

## Java / Spring Boot

### Naming

| Kind | Convention |
| --- | --- |
| Packages | `...claims.<module>` (`auth`, `users`, `claims`, …) |
| Classes | `ClaimService`, `ClaimController`, `AssignClaimRequest` |
| DB tables | `snake_case` singular or plural — pick one and stick to it (**PROPOSED:** plural `claims`, `users`) |
| JSON fields | `camelCase` |

### Layering

- Controller → Service → Repository
- Controllers speak DTOs only
- Business rules and authZ checks in services (never “UI-only” security)
- Central `@ControllerAdvice` for exceptions

### API response envelope (**PROPOSED**)

Success:

```json
{
  "success": true,
  "data": {},
  "meta": { "page": 0, "size": 20, "totalElements": 0 }
}
```

Error:

```json
{
  "success": false,
  "error": {
    "code": "CLAIM_INVALID_TRANSITION",
    "message": "Human-readable summary",
    "details": []
  }
}
```

### HTTP status guide

| Situation | Status |
| --- | --- |
| Validation failure | 400 |
| Unauthenticated | 401 |
| Authenticated but forbidden | 403 |
| Missing resource | 404 |
| Invalid lifecycle transition / duplicate assign race loser | 409 |
| Success create | 201 |
| Success other | 200 |

### Validation & security

- Bean Validation on request DTOs
- BCrypt for passwords; never log tokens or password hashes
- JWT short-lived access only; store role + subject claims
- `@PreAuthorize` / role checks + ownership assertions
- Multipart: allowlist content types; size limit via config

### Database

- Flyway migrations only — no Hibernate `ddl-auto=update` in committed config
- Seed data in a clearly named migration or `R__` repeatable script (**PROPOSED:** versioned `V2__seed_users.sql` with bcrypt hashes generated at build/docs time — passwords defined in migration comments as placeholders for local use only)
- Transactions around assignment, release, withdraw, decide, settle

### Testing (backend)

- JUnit 5
- Prefer `@SpringBootTest` + MockMvc or WebTestClient for authZ paths
- Mandatory scenarios listed in `docs/implementation-spec.md` § Tests and each feature spec
- Deterministic tests; no reliance on wall-clock flakiness beyond controlled clocks if needed

## React / TypeScript

### Structure

Follow confirmed layout in `architecture.md` / owner spec. Feature folders own their hooks, API calls, and pages.

### Patterns

- TanStack Query v5 for server state; React Context **only** for auth session
- No Redux (**CONFIRMED**)
- Axios instance in `src/lib/api.ts` attaching Bearer token
- shadcn/ui primitives; prefer Sonner toasts on new Tailwind v4 projects
- Loading / empty / error states for every data view
- Confirm dialogs for withdraw, release, approve, reject, settle

### Naming

- Components `PascalCase`
- Hooks `useCamelCase`
- Files match primary export

### Testing (frontend)

- Vitest + Testing Library for critical forms and role route guards (**PROPOSED**)
- Do not duplicate backend rule tests in the UI; focus on UX wiring

## Git commits

Format (**PROPOSED**):

```
type(scope): short imperative summary

Optional body: what / why, link issue.
```

Types: `docs`, `feat`, `fix`, `test`, `chore`, `refactor`.

Examples:

- `docs: add claim-assignment feature spec`
- `feat(assignments): enforce atomic pickup with conditional update`
- `test(claims): two officers cannot assign same claim`

Do not invent fake “WIP” noise; small meaningful commits beat one giant dump (brief grades history).

## Documentation updates

When behaviour changes:

1. Update the owning feature spec (single source for that API/rule)
2. Link from overview/architecture only if structural
3. Tick progress tracker
4. Journal entry if an AI decision was accepted/challenged/overridden
