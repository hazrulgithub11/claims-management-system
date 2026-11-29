# 018 — Documents: upload, list, download

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:documents`, `size:M`
- **Depends on:** [012](012-list-and-view-claims-role-scoped.md), [009](009-audit-module.md)
- **Spec / design:** [feature-specs/document-management.md](../feature-specs/document-management.md); [architecture-decisions/ADR-0008-local-disk-document-storage.md](../architecture-decisions/ADR-0008-local-disk-document-storage.md)

## Goal
Store claim documents on local disk with authorized access.

## Acceptance criteria
- [ ] `DocumentStorage` interface + `LocalDiskDocumentStorage` (root `APP_STORAGE_DIR`, created at startup, path `<claimId>/<uuid>.<ext>`).
- [ ] Upload: multipart limits (10 MB), type whitelist, status lock, 20-per-claim limit, sanitised original name, audit `DOCUMENT_UPLOADED`; write-file-then-row with cleanup on failure.
- [ ] List and streamed download with role-scoped access; document must belong to the claim in the path.
- [ ] Tests: document spec AC 1–9 using a temp storage dir.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
