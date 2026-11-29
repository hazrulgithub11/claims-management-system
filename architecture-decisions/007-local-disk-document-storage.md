# ADR-007: Document storage on local disk

- **Status:** Accepted (**CONFIRMED** owner MVP decision)
- **Date:** 2026-11-29

## Context

Claims need supporting documents. Brief forbids public hosting; MVP must run locally. Cloud object stores add credentials and complexity.

## Problem

Where to put binary files for upload/download during local assessment.

## Options

1. **Local filesystem** path via env  
2. **PostgreSQL bytea** — simple but bloats DB backups  
3. **S3-compatible / Netlify Blobs / etc.** — against “keep local / no public hosting” spirit for MVP extras

## Decision

**Option 1.** Store files under `DOCUMENT_STORAGE_PATH`; persist metadata in `claim_documents`.

## Consequences

- **+** Zero cloud deps; easy to demo  
- **−** Not multi-instance safe; files lost if disk wiped — acceptable for assessment  
- **−** Must sanitize paths and allowlist MIME types (see feature spec)
