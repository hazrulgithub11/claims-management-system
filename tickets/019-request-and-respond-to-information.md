# 019 — Request and respond to information

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:claims`, `size:S`
- **Depends on:** [015](015-atomic-pickup.md), [018](018-documents-upload-list-download.md)
- **Spec / design:** [feature-specs/claim-assessment.md](../feature-specs/claim-assessment.md)

## Goal
Implement the information loop between officer and claimant.

## Acceptance criteria
- [ ] `POST /api/claims/{id}/request-information` (assigned officer, UNDER_REVIEW) → INFORMATION_REQUESTED + OPEN request + audit.
- [ ] `POST /api/claims/{id}/respond-information` (claimant owner) → UNDER_REVIEW, request RESPONDED, optional `documentIds` linked (must belong to the claim and the claimant), audit `INFORMATION_PROVIDED`.
- [ ] `GET /api/claims/{id}/information-requests` role-scoped, with name masking for claimants.
- [ ] `ClaimDetailResponse.openInformationRequest` populated.
- [ ] Tests: assessment spec AC 1–4.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
