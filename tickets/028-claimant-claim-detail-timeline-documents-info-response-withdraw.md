# 028 — Claimant: claim detail (timeline, documents, info response, withdraw)

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:claims`, `area:documents`, `size:M`
- **Depends on:** [027](027-claimant-overview-my-claims-submit-claim.md), [013](013-withdraw-claim.md), [018](018-documents-upload-list-download.md), [019](019-request-and-respond-to-information.md), [024](024-claim-timeline.md)
- **Spec / design:** [feature-specs/claim-assessment.md](../feature-specs/claim-assessment.md); [feature-specs/claim-withdrawal.md](../feature-specs/claim-withdrawal.md); [feature-specs/document-management.md](../feature-specs/document-management.md); [feature-specs/audit-log.md](../feature-specs/audit-log.md)

## Goal
Let claimants follow and act on a claim.

## Acceptance criteria
- [ ] Detail page: summary, status, decision (amount/reason when decided), timeline, documents (upload + download via blob).
- [ ] Open information request panel: message from officer, reply form with optional file uploads linked via `documentIds`.
- [ ] Withdraw button only when `allowedActions` includes `WITHDRAW`; confirm dialog with required reason.
- [ ] Mutations invalidate claim, timeline and documents queries; toasts on success/error.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
