# 007 — Security configuration (JWT resource server, BCrypt, CORS)

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:auth`, `area:security`, `size:M`
- **Depends on:** [002](002-backend-scaffold-spring-boot-4-1-java-21-maven.md), [005](005-global-error-handling-and-api-conventions.md)
- **Spec / design:** [feature-specs/auth-and-authorization.md](../feature-specs/auth-and-authorization.md); [architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md](../architecture-decisions/ADR-0004-jwt-auth-with-resource-server.md); [architecture.md](../architecture.md) §6

## Goal
Configure stateless JWT security with role mapping and URL rules.

## Acceptance criteria
- [ ] `SecurityFilterChain`: stateless, CSRF disabled, CORS from `APP_CORS_ALLOWED_ORIGINS`, URL rules from auth spec §8, `oauth2ResourceServer(jwt)` with custom `JwtAuthenticationConverter` mapping `roles` claim → `ROLE_*`.
- [ ] `JwtDecoder` = `NimbusJwtDecoder.withSecretKey(...)` (HS256); `JwtEncoder` = `NimbusJwtEncoder` with the same key; `TokenService.issue(user)` sets `iss, sub, email, name, roles, iat, exp`.
- [ ] Startup fails if `APP_JWT_SECRET` < 32 bytes.
- [ ] `@EnableMethodSecurity` on; `BCryptPasswordEncoder` bean; `CurrentUser` helper reads id and role from the JWT.
- [ ] ProblemDetail `AuthenticationEntryPoint` (401 `UNAUTHENTICATED`) and `AccessDeniedHandler` (403 `FORBIDDEN`).
- [ ] Tests: no token → 401 JSON; expired token → 401; bad signature → 401; wrong role on `/api/management/dashboard` → 403.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
