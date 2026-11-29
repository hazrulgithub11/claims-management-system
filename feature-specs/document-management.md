# Feature spec: Document management

**Phase:** 2–3  
**Related ADR:** `architecture-decisions/007-local-disk-document-storage.md`

## Objective

Allow authorized users to upload and list documents attached to a claim, storing files on local disk and metadata in PostgreSQL.

## Business requirements

| Req | Status |
| --- | --- |
| Claimants upload docs related to their claim | **CONFIRMED** owner |
| Officers review docs while assessing | **CONFIRMED** owner |
| Storage on local disk for MVP | **CONFIRMED** owner decision |
| No public hosting of the app | **CONFIRMED** brief |

## User stories

1. As a claimant, I upload supporting files to my claim.  
2. As an officer/manager with view rights, I list and download documents for claims I can access.

## Acceptance criteria

1. **Given** claimant owns claim (non-terminal preferred), **When** `POST` multipart document, **Then** 201, file on disk under `DOCUMENT_STORAGE_PATH`, metadata row, audit.  
2. **Given** authorized viewer, **When** `GET` documents, **Then** 200 list without exposing raw server paths to other tenants (**PROPOSED:** return document id + fileName + fileType + uploadedAt; download via authenticated endpoint).  
3. **Given** unauthorized user, **When** upload/list, **Then** 403/404.  
4. **Given** disallowed MIME or oversize file, **When** upload, **Then** 400.

## Business rules

- Upload allowed for: claim owner claimant; active assignee officer; manager (**PROPOSED**).  
- **PROPOSED:** block uploads on `WITHDRAWN` / `SETTLED` / `REJECTED` (409) — simplest integrity rule.  
- Allowlist **PROPOSED:** `application/pdf`, `image/jpeg`, `image/png`.  
- Max size from `DOCUMENT_MAX_SIZE_BYTES` (**PROPOSED** default 5_242_880).  
- Filenames sanitized; storage key opaque (uuid) (**PROPOSED**).

## API endpoints

### `POST /api/claims/{id}/documents`

Auth: per rules above  
Content-Type: `multipart/form-data` field `file`

Response `201`:

```json
{
  "success": true,
  "data": {
    "id": "uuid",
    "claimId": "uuid",
    "fileName": "report.pdf",
    "fileType": "application/pdf",
    "uploadedAt": "iso-8601",
    "uploadedBy": "uuid"
  }
}
```

Do **not** return absolute `storagePath` to clients (**PROPOSED**).

### `GET /api/claims/{id}/documents`

Auth: can-view claim  

Response `200`: `{ success, data: DocumentMeta[] }`

### `GET /api/claims/{id}/documents/{documentId}` (**PROPOSED** download)

Auth: can-view claim  
Response: file stream `200` with content-type; `404` if missing.

## DB implications

- `claim_documents` metadata  
- Disk path stored server-side only  
- Orphan file cleanup on failed TX **PROPOSED** best-effort

## Authorization

Same can-view rules as claim detail; upload subset as above.

## Edge cases

- Empty file → 400  
- Path traversal in filename → rejected  
- Disk full → 500 with generic message  

## Tests

- Claimant uploads to own claim  
- Other claimant cannot list docs  
- Officer assignee can list  
- Reject invalid content type
