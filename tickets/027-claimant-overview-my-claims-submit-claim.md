# 027 — Claimant: overview, my claims, submit claim

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:claims`, `size:S`
- **Depends on:** [026](026-role-layouts-and-navigation.md), [011](011-submit-claim-and-markets-config.md), [012](012-list-and-view-claims-role-scoped.md)
- **Spec / design:** [feature-specs/claim-submission.md](../feature-specs/claim-submission.md)

## Goal
Give claimants a home page, a claims list and a submit form.

## Acceptance criteria
- [ ] Overview: counts by status for own claims + recent claims.
- [ ] My claims: table with status badge, reference, type, date, estimated loss; pagination; empty state.
- [ ] Submit form: type, market (from `/api/config/markets`), incident date (not future), description, estimated loss; optional file uploads after creation; toast + redirect to detail.
- [ ] Loading/empty/error states present.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
