# 033 — Contract alignment and optional OpenAPI

- **Phase:** 4
- **Labels:** `phase:4`, `area:backend`, `area:frontend`, `area:api`, `size:S`
- **Depends on:** [032](032-manager-and-team-reports-pages.md)
- **Spec / design:** [architecture.md](../architecture.md) §8; [code-standards.md](../code-standards.md) §4

## Goal
Make sure frontend types match backend DTOs exactly; optionally publish OpenAPI.

## Acceptance criteria
- [ ] Every `types.ts` matches the DTOs in the feature specs and the actual JSON (spot-check each endpoint with a real call).
- [ ] Error codes handled consistently in the UI (409 conflicts refresh data; 403/404 show a friendly page).
- [ ] Optional: add `springdoc-openapi-starter-webmvc-ui` (3.1.x–3.2.x for Boot 4.1), Swagger UI at `/swagger-ui.html` in dev only; record in tracker.
- [ ] No contract drift left; specs updated if any shape changed.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
