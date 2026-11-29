# 029 — Officer: queue and my claims

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:assignments`, `size:S`
- **Depends on:** [026](026-role-layouts-and-navigation.md), [014](014-shared-queue-endpoint.md), [015](015-atomic-pickup.md), [012](012-list-and-view-claims-role-scoped.md)
- **Spec / design:** [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md)

## Goal
Let officers see the shared queue, pick up claims and see their own claims.

## Acceptance criteria
- [ ] Overview: own counts by status (from `GET /api/claims?scope=assigned`).
- [ ] Queue page: oldest first, filters by type/market, Pick up button; on 409 `CLAIM_ALREADY_ASSIGNED` show a clear toast and refresh the queue.
- [ ] My claims page with status filter tabs.
- [ ] Optional (cut first if short of time): Team page with read-only workload/performance (OQ-04).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
