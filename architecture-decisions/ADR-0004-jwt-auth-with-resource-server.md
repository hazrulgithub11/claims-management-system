# ADR-0004: JWT access token, BCrypt and RBAC using Spring Security's OAuth2 Resource Server

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** JWT (short-lived access token only), BCrypt, RBAC, Spring Security: CONFIRMED (owner). Verification mechanism, algorithm, TTL, storage: PROPOSED.

## Context
The app issues its own tokens (no external identity provider). Roles: CLAIMANT, OFFICER, MANAGER. Spring Security 7.x ships JWT support in the OAuth2 Resource Server module, including `NimbusJwtDecoder.withSecretKey(...)` for a single symmetric key and `JwtGrantedAuthoritiesConverter.setAuthoritiesClaimName(...)` for a custom roles claim (https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html). Password hashing: https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html .

## Problem
What is the simplest correct way to issue and verify JWTs and apply role checks?

## Options considered
1. **Custom `OncePerRequestFilter` + a JWT library (e.g. jjwt)** — common in tutorials; but we hand-write parsing, expiry checks, error responses and SecurityContext setup. More code to defend, easy to get subtly wrong.
2. **Spring Security OAuth2 Resource Server (`spring-boot-starter-security-oauth2-resource-server`) with HS256 secret** — framework validates signature and expiry, returns standard 401s with `WWW-Authenticate`, maps claims to authorities. We only write token issuing (`NimbusJwtEncoder`) and the login endpoint.
3. **Full authorization server (Spring Authorization Server / Keycloak)** — realistic for production, far too heavy for the time box.
4. **Server sessions + cookies** — simple, but the owner confirmed JWT.

## Decision
Option 2.
- HS256, secret from `APP_JWT_SECRET` (≥ 32 random bytes; app fails to start if shorter).
- Access token TTL `APP_JWT_TTL_MINUTES`, default **30**. No refresh token; user logs in again after expiry.
- Claims: `sub` (user id), `email`, `name`, `roles`, `iss`, `iat`, `exp`. Roles mapped to `ROLE_*` authorities.
- `SecurityFilterChain`: stateless, CSRF off (no cookies), CORS from `APP_CORS_ALLOWED_ORIGINS`, URL rules + `@EnableMethodSecurity` + ownership checks in services ([architecture.md §6](../architecture.md#6-authentication-and-authorization)).
- BCrypt `PasswordEncoder` (default strength 10).
- Frontend keeps the token in memory, mirrored to `sessionStorage`.

## Consequences
- Very little custom security code; the panel can be shown that verification is done by Spring.
- Deactivating a user does not revoke an already-issued token until it expires (max 30 min). Acceptable; noted as a known limitation.
- `sessionStorage` is readable by injected scripts (XSS). Mitigation: React escapes output by default, no `dangerouslySetInnerHTML`. An httpOnly cookie would need CSRF handling — out of scope.
- Login errors return a generic "invalid email or password" (no user enumeration).
