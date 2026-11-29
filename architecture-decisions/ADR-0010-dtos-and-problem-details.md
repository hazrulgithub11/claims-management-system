# ADR-0010: DTOs only, and RFC 9457 Problem Details for errors

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** "DTOs only, consistent response shape, proper status codes, validation, centralised exception handling, pagination": CONFIRMED (owner). Exact format: PROPOSED.

## Context
The frontend needs one predictable error shape for toasts and form field errors. Spring Framework has built-in `ProblemDetail`, `ErrorResponse` and `ResponseEntityExceptionHandler` implementing RFC 9457 (https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html, https://www.rfc-editor.org/rfc/rfc9457).

## Problem
What response and error format should every endpoint use?

## Options considered
1. **Custom envelope** `{ success, data, error }` on every response — uniform, but non-standard and duplicates HTTP status.
2. **Plain resource bodies for success + RFC 9457 ProblemDetail for errors** — standard, supported natively by Spring, simple for clients.

## Decision
Option 2.
- Request/response DTOs are Java `record`s in each module's `api` package. Entities never leave the application layer.
- Lists use `PageResponse<T>` (`content, page, size, totalElements, totalPages`); do not return Spring's `Page` directly (its JSON shape is not a stable contract).
- One `@RestControllerAdvice` (`GlobalExceptionHandler extends ResponseEntityExceptionHandler`) in `shared` maps exceptions to `ProblemDetail` with: `type` (`https://claims-platform.local/problems/<code-kebab>`; not required to resolve), `title`, `status`, `detail`, `instance`, extension `code`, and for validation `errors: [{field, message}]`.
- Domain exceptions: `NotFoundException` (404), `ForbiddenOperationException` (403), `InvalidStateTransitionException` (409, `INVALID_STATE_TRANSITION`), `ClaimAlreadyAssignedException` (409, `CLAIM_ALREADY_ASSIGNED`), `ConflictException` (409, e.g. `EMAIL_ALREADY_REGISTERED`), `ObjectOptimisticLockingFailureException` (409, `CONCURRENT_MODIFICATION`), validation (400, `VALIDATION_FAILED`), file errors (413 `FILE_TOO_LARGE`, 415 `UNSUPPORTED_FILE_TYPE`). Security 401/403 from the filter chain also return ProblemDetail JSON (custom `AuthenticationEntryPoint` / `AccessDeniedHandler`).
- Never leak stack traces or SQL in `detail`.

## Consequences
- The frontend has one `parseProblem()` helper in `lib/api.ts`.
- Error `code` values are part of the contract; list them in each feature spec.
