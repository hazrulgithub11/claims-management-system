# ADR-0008: Local disk document storage

- **Status:** Accepted
- **Date:** 2026-11-29
- **Label:** PROPOSED

## Context
Claimants upload supporting documents; officers review them (CONFIRMED). The app must run locally with no public hosting (CONFIRMED).

## Problem
Where should uploaded files live?

## Options considered
1. **PostgreSQL `bytea`** — one store, transactional; bloats the DB, slower, awkward streaming.
2. **Local filesystem + metadata row** — simplest; streams well; files outside git.
3. **S3-compatible object storage (e.g. MinIO container)** — production-like; another container and SDK; more setup time.

## Decision
**Option 2.** Files stored under `APP_STORAGE_DIR` (default `./data/uploads`, git-ignored) as `<claimId>/<uuid>.<ext>`; metadata in `claim_documents`. Behind a small `DocumentStorage` interface (`store`, `load`, `delete`) so S3 can replace it later. Downloads only through `GET /api/claims/{id}/documents/{documentId}/content` with the same authorization as the claim. Original filenames are never used as paths.

## Consequences
- No extra infrastructure. Not suitable for multiple app instances (acceptable).
- If the DB transaction fails after the file is written, an orphan file may remain. Mitigation: write file first, insert row, on exception delete file (best effort). Documented as a known limitation.
- Limits (types, size) are defined in the [document-management spec](../feature-specs/document-management.md).
