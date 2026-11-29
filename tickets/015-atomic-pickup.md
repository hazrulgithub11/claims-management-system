# 015 — Atomic pickup

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:assignments`, `area:concurrency`, `size:M`
- **Depends on:** [009](009-audit-module.md), [010](010-claim-domain-and-state-machine.md), [014](014-shared-queue-endpoint.md)
- **Spec / design:** [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md); [architecture-decisions/ADR-0005-atomic-claim-assignment.md](../architecture-decisions/ADR-0005-atomic-claim-assignment.md); [architecture.md](../architecture.md) §9

## Goal
Let exactly one officer pick up a claim, even under concurrent requests.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/assign` uses the conditional `@Modifying` UPDATE from ADR-0005 (with version increment), then inserts the ACTIVE assignment and audit row in the same transaction.
- [ ] 0 rows updated → 404 if claim missing, 409 `CLAIM_ALREADY_ASSIGNED` if already taken, else 409 `INVALID_STATE_TRANSITION`.
- [ ] `DataIntegrityViolationException` on the partial unique index → 409 `CLAIM_ALREADY_ASSIGNED`.
- [ ] Tests: assignment spec AC 2–4; **mandatory test 4** `ConcurrentPickupIT.onlyOneOfTwoConcurrentPickupsSucceeds` using two threads released together (`CountDownLatch`) against Testcontainers PostgreSQL: one 200, one 409, one ACTIVE row, one `CLAIM_ASSIGNED` audit row.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
