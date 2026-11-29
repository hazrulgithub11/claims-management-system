# 005 — Global error handling and API conventions

- **Phase:** 1
- **Labels:** `phase:1`, `area:backend`, `area:api`, `size:S`
- **Depends on:** [002](002-backend-scaffold-spring-boot-4-1-java-21-maven.md)
- **Spec / design:** [architecture-decisions/ADR-0010-dtos-and-problem-details.md](../architecture-decisions/ADR-0010-dtos-and-problem-details.md); [architecture.md](../architecture.md) §8.1; [code-standards.md](../code-standards.md) §2.5

## Goal
Make every error a RFC 9457 ProblemDetail with a stable `code`, and add the shared pagination DTO.

## Acceptance criteria
- [ ] `GlobalExceptionHandler extends ResponseEntityExceptionHandler` in `shared.error` maps all domain exceptions and framework errors listed in ADR-0010 to ProblemDetail with `code` (and `errors[]` for validation).
- [ ] Domain exception classes created in `shared.error`.
- [ ] `PageResponse<T>` record + mapper from Spring `Page`.
- [ ] Security 401/403 handlers (wired in 007) produce the same ProblemDetail JSON.
- [ ] Unknown exception → 500 `INTERNAL_ERROR` with generic detail; stack trace only in logs.
- [ ] WebMvc slice tests cover: validation error (400 with `errors[]`), not found (404), conflict (409), unknown (500).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
