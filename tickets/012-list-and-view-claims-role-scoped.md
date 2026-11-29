# 012 — List and view claims (role-scoped)

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:claims`, `area:security`, `size:S`
- **Depends on:** [011](011-submit-claim-and-markets-config.md)
- **Spec / design:** [feature-specs/claim-submission.md](../feature-specs/claim-submission.md)

## Goal
Return claims according to role and ownership, with filters and pagination.

## Acceptance criteria
- [ ] `GET /api/claims` with role scoping, filters (`status`, `type`, `market`, `q`, `officerId`, `scope`), whitelisted `sort`, `size` cap 100, `PageResponse`.
- [ ] `GET /api/claims/{id}`: claimant non-owner → 404; officer not assigned and not in queue → 403 `CLAIM_NOT_ASSIGNED_TO_YOU`; manager → all.
- [ ] Tests: submission spec AC 5–10, including **mandatory test 1** `ClaimAccessIT.claimantCannotReadAnotherClaimantsClaim`.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
