# Feature Spec: Document Management

**Decisions:** [ADR-0008](../architecture-decisions/ADR-0008-local-disk-document-storage.md) · **Architecture:** [§11](../architecture.md#11-document-storage) · **Tickets:** 018, 028, 030

## 1. Objective
Claimants upload supporting documents to their claims (at submission time or when asked for information); officers and managers can list and download them.

## 2. Business requirements
| ID | Requirement | Label |
|---|---|---|
| DOC-1 | Claimants upload supporting documents. | CONFIRMED (owner) |
| DOC-2 | Officers review submitted documents. | CONFIRMED (owner) |
| DOC-3 | Managers view all claim details (including documents). | CONFIRMED (owner) |
| DOC-4 | Allowed types: PDF, JPEG, PNG. Max 10 MB per file; max 20 documents per claim. | PROPOSED (OQ-08) |
| DOC-5 | Upload allowed while the claim is `PENDING_ASSIGNMENT`, `UNDER_REVIEW` or `INFORMATION_REQUESTED`. | PROPOSED (OQ-11) |
| DOC-6 | Only claimants upload; staff only read. | PROPOSED (OQ-11) |
| DOC-7 | Documents are never deleted in MVP. | PROPOSED |

## 3. User stories
- As a **claimant**, I want to attach photos and reports to my claim.
- As an **officer**, I want to open the documents on a claim assigned to me.
- As a **manager**, I want to open documents on any claim.

## 4. Acceptance criteria
1. **Given** claimant C's `PENDING_ASSIGNMENT` claim, **when** C uploads a 2 MB PDF, **then** 201 with document metadata; the file exists under `APP_STORAGE_DIR/<claimId>/<uuid>.pdf`; audit `DOCUMENT_UPLOADED`.
2. **Given** a 12 MB file, **then** 413 `FILE_TOO_LARGE`.
3. **Given** a `.exe` or a file whose content type is not allowed, **then** 415 `UNSUPPORTED_FILE_TYPE`.
4. **Given** a claim in `APPROVED`/`REJECTED`/`SETTLED`/`WITHDRAWN`, **when** uploading, **then** 409 `DOCUMENTS_LOCKED`.
5. **Given** another claimant's claim, **when** uploading, listing or downloading, **then** 404.
6. **Given** the assigned officer or any manager, **when** `GET /api/claims/{id}/documents`, **then** 200 with the list; **when** downloading, **then** 200 with the file bytes, correct `Content-Type`, and `Content-Disposition: attachment; filename="<original>"`.
7. **Given** an officer not assigned (claim not in queue), **when** listing or downloading, **then** 403.
8. **Given** a document id that belongs to a different claim than `{id}`, **then** 404.
9. **Given** the 21st upload on a claim, **then** 409 `DOCUMENT_LIMIT_REACHED`.

## 5. Business rules
- Content type checked from the request **and** by file extension whitelist (`.pdf`, `.jpg`, `.jpeg`, `.png`). Magic-byte sniffing optional. (PROPOSED)
- Stored filename is a random UUID; original name kept only in DB (sanitised: path separators removed, ≤ 255 chars).
- Spring multipart limits: `spring.servlet.multipart.max-file-size=10MB`, `max-request-size=11MB`; `MaxUploadSizeExceededException` → 413 ProblemDetail.
- Write file first, then insert row; on failure delete the file (best effort).
- Downloads are streamed (`Resource`), never served as static files.

## 6. API

### `POST /api/claims/{id}/documents` — CLAIMANT (owner), `multipart/form-data`
Part `file` (required). Optional part `informationRequestId` is **not** used; linking happens in respond-information via `documentIds` (keeps upload simple).
Response `201`, `Location: /api/claims/{id}/documents/{documentId}/content`:
```json
{ "id": 31, "fileName": "police-report.pdf", "fileType": "application/pdf", "sizeBytes": 2048000,
  "uploadedBy": { "id": 7, "name": "Aisha Rahman" }, "uploadedAt": "2026-11-22T09:00:00Z", "informationRequestId": null }
```
Errors: 400 (missing file), 404, 409 `DOCUMENTS_LOCKED` / `DOCUMENT_LIMIT_REACHED`, 413, 415.

### `GET /api/claims/{id}/documents` — role-scoped like claim view
Response `200`: array of the DTO above, oldest first.

### `GET /api/claims/{id}/documents/{documentId}/content` — role-scoped
Response `200`: binary body. Errors: 403, 404.

Frontend note: download through Axios with `responseType: 'blob'` (the token is in a header, so a plain `<a href>` will not work).

## 7. Database implications
`claim_documents` (see ERD); index on `(claim_id)`. `storage_path` is relative to `APP_STORAGE_DIR`.

## 8. Authorization
| Action | CLAIMANT | OFFICER | MANAGER |
|---|---|---|---|
| Upload | owner, allowed statuses | ❌ 403 | ❌ 403 |
| List / download | owner | queue claim or assigned | all |

## 9. Edge cases
- Same file uploaded twice → two documents (no dedup). 
- Storage directory missing → created at startup; not writable → startup fails with clear message.
- Filename with `../` → sanitised; never used in the path.

## 10. Tests
- Integration (temp dir via `@TempDir` + `@DynamicPropertySource`): AC 1–9.
- Unit: filename sanitiser; type whitelist.

## 11. Open questions
OQ-08 (limits), OQ-11 (who uploads, in which statuses).
