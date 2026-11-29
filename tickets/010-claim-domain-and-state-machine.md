# 010 — Claim domain and state machine

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:claims`, `area:domain`, `size:S`
- **Depends on:** [003](003-flyway-baseline-schema.md)
- **Spec / design:** [architecture-decisions/ADR-0011-claim-state-machine-in-domain.md](../architecture-decisions/ADR-0011-claim-state-machine-in-domain.md); [architecture.md](../architecture.md) §7

## Goal
Encode the lifecycle once, in the domain, and prove every invalid transition is rejected.

## Acceptance criteria
- [ ] `ClaimStatus` (7 values), `ClaimTransition` (SUBMIT, PICK_UP, RELEASE, REQUEST_INFO, PROVIDE_INFO, APPROVE, REJECT, SETTLE, WITHDRAW, plus manager variants for OQ-01) with allowed `from` states exactly as architecture.md §7.
- [ ] `Claim.apply(transition)` changes status or throws `InvalidStateTransitionException`.
- [ ] `ClaimLifecycleService` in `claims.application` is the only public way other modules change claim status.
- [ ] `AllowedActionsCalculator` returns actions for (claim, current user) — used for `allowedActions` in DTOs.
- [ ] `ClaimStateMachineTest` (pure unit, parameterised) covers **every** status × transition pair (mandatory test 10, unit part).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
