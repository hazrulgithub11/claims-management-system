# 011 — Submit claim and markets config

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:claims`, `size:S`
- **Depends on:** [008](008-auth-endpoints-register-login-me.md), [010](010-claim-domain-and-state-machine.md)
- **Spec / design:** [feature-specs/claim-submission.md](../feature-specs/claim-submission.md)

## Goal
Let a claimant submit a claim and expose the market list.

## Acceptance criteria
- [ ] `POST /api/claims` per spec: validation, reference `CLM-<year>-<6 digits>` from `claim_reference_seq`, currency from `APP_MARKETS`, status PENDING_ASSIGNMENT, audit `CLAIM_SUBMITTED`; 201 + `Location`.
- [ ] `GET /api/config/markets` returns configured markets.
- [ ] `ClaimDetailResponse` mapper incl. `allowedActions` and claimant-facing name masking (OQ-10).
- [ ] Tests: submission spec AC 1–4.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
