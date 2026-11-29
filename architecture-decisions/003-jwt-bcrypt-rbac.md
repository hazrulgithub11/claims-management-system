# ADR-003: JWT short-lived access token + BCrypt + RBAC

- **Status:** Accepted (**CONFIRMED** owner)
- **Date:** 2026-11-29

## Context

Three roles (claimant, officer, manager) share one app. Server must enforce ownership and role rules.

## Problem

Choose authentication/authorization suitable for a local MVP demo without overbuilding identity platform features.

## Options

1. **Session cookies + server session**  
2. **JWT access + refresh tokens**  
3. **JWT short-lived access token only + BCrypt + RBAC**  
4. **OAuth2/OIDC external IdP**

## Decision

**Option 3.** BCrypt password hashes; issue short-lived JWT on login; RBAC via Spring Security; no refresh-token rotation in MVP.

## Consequences

- **+** Stateless API; simple React Context storage of token  
- **+** Matches owner confirmation exactly  
- **−** Users re-login after expiry (acceptable for assessment)  
- **−** XSS risk if token in localStorage — mitigate with short TTL; document for walkthrough  
- Refresh tokens / SSO explicitly out of MVP (**PROPOSED** exclusion)
