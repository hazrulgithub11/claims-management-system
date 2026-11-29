# 024 — Claim timeline

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:audit`, `area:claims`, `size:S`
- **Depends on:** [021](021-settle.md), [018](018-documents-upload-list-download.md), [013](013-withdraw-claim.md), [017](017-manager-reassign-officers-list-and-assignment-history.md)
- **Spec / design:** [feature-specs/audit-log.md](../feature-specs/audit-log.md)

## Goal
Show a claim's history from the audit log, filtered for claimants.

## Acceptance criteria
- [ ] `GET /api/claims/{id}/timeline` role-scoped; staff see all events; claimants see only claimant-visible events with masking (spec §3, OQ-10); backend-built `summary` text.
- [ ] Tests: audit spec AC 3–5.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
