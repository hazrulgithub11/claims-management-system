# 030 — Officer: assessment page

- **Phase:** 3
- **Labels:** `phase:3`, `area:frontend`, `area:claims`, `area:decisions`, `size:M`
- **Depends on:** [029](029-officer-queue-and-my-claims.md), [016](016-release-claim.md), [019](019-request-and-respond-to-information.md), [020](020-approve-and-reject.md), [021](021-settle.md), [024](024-claim-timeline.md)
- **Spec / design:** [feature-specs/claim-assessment.md](../feature-specs/claim-assessment.md); [feature-specs/claim-assignment.md](../feature-specs/claim-assignment.md); [feature-specs/document-management.md](../feature-specs/document-management.md)

## Goal
Give officers everything needed to assess a claim on one page.

## Acceptance criteria
- [ ] Claim details, documents (download), information requests and responses, timeline, assignment history.
- [ ] Actions shown from `allowedActions`: Request information (message), Approve (settlement amount), Reject (reason), Settle, Release (reason) — each with confirm dialog and validation.
- [ ] After each action: invalidate queries, toast, page reflects new status.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
