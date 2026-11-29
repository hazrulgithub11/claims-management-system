# 034 — Freshness and cache invalidation

- **Phase:** 4
- **Labels:** `phase:4`, `area:frontend`, `size:S`
- **Depends on:** [033](033-contract-alignment-and-optional-openapi.md)
- **Spec / design:** [architecture.md](../architecture.md) §4.2, §10; [architecture-decisions/ADR-0007-rest-only-no-kafka.md](../architecture-decisions/ADR-0007-rest-only-no-kafka.md)

## Goal
Make status changes by other users appear without manual reload.

## Acceptance criteria
- [ ] `refetchInterval: 30_000` on claim detail, queue, my claims and manager summary; `refetchOnWindowFocus` left on.
- [ ] All mutations invalidate the right query keys (claim, lists, queue, management).
- [ ] Manual check recorded: officer picks up a claim in one browser; claimant sees UNDER_REVIEW within 30 s in another.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
