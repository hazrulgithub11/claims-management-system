# AI workflow rules

Rules for any AI coding tool working on this repository (Cursor, Google Antigravity, others). Docs are the source of truth — **not** chat history.

## Status labels (mandatory)

When writing or changing docs/code comments about requirements:

- **CONFIRMED** — stated in `docs/assessment-brief.txt` or `docs/implementation-spec.md`
- **PROPOSED** — engineering choice recorded in an ADR or spec; may be refined with evidence
- **OPEN** — unresolved; must not be silently filled with invented business rules

## Skills & collaboration patterns

Prefer a plan-before-code loop for non-trivial work:

1. **Plan** — Compound Engineering style (`ce-plan` / brainstorm): decompose into verifiable slices  
2. **Research** — verify versions and APIs against official docs (`grill-with-docs` mindset)  
3. **Specify** — update or cite `feature-specs/` (`to-spec`) before coding  
4. **Ticket** — work from a GitHub issue or `tickets/NNN-*.md` (`to-tickets`)  
5. **Execute** — `ce-work` / `lfg`-style implementation of **one** ticket  
6. **Validate** — run the tests listed in the feature spec; never claim green without evidence  
7. **Record** — update `progress-tracker.md` + `AI-WORKING-JOURNAL.md` + meaningful commit  

Do not skip documentation updates when behaviour or contracts change.

## Never invent requirements

- Do **not** add roles, statuses, markets, metrics, or endpoints that are not **CONFIRMED** or already **PROPOSED** in docs.
- If the brief is silent, mark **OPEN** in `progress-tracker.md` and pick the **simplest defensible** option only when the owner spec already allows it — then record it as **PROPOSED** in an ADR or feature spec before coding.
- Brief wins on assessment constraints (time, no public hosting, no Chubb branding, AI journal). Owner stack overrides (React, no Kafka, etc.) are already ADRs — do not revert them without a new ADR.

## GitHub issue / ticket workflow

1. Pick the next open issue ordered by phase (see Issues or `tickets/README.md`).
2. Read the linked `feature-specs/<file>.md` end-to-end.
3. Implement only that slice; keep the change independently verifiable.
4. Add/adjust automated tests named in the spec (especially the 12 mandatory backend rules).
5. Update `progress-tracker.md` (done / pending / bugs).
6. Append a factual journal entry.
7. Commit with the conventions in `code-standards.md`.

## Validation bar

- Compile/typecheck must pass before starting the next phase.
- Critical flows must not ship placeholder buttons.
- Race on assignment must be proven by a test (two officers, one success).
- AuthZ failures return 403, not 500.

## Ambiguity handling

1. Search docs for an existing **CONFIRMED** / **PROPOSED** answer.  
2. If missing → add **OPEN** to `progress-tracker.md`.  
3. Choose simplest option consistent with brief + owner spec → document as **PROPOSED**.  
4. Proceed.

---

## Antigravity handoff (read this first)

Google Antigravity (or any successor agent) must be able to build the app **without** prior chat history.

### Read order (mandatory)

1. `README.md` — summary, local setup plan, seed plan  
2. `docs/assessment-brief.txt` — assessment authority  
3. `docs/implementation-spec.md` — owner-confirmed MVP decisions  
4. `project-overview.md` — scope & exclusions  
5. `architecture.md` — stack, diagrams, ERD, lifecycle  
6. `ai-workflow-rules.md` (this file)  
7. `code-standards.md`  
8. `progress-tracker.md` — current milestone & OPEN questions  
9. Relevant `feature-specs/<feature>.md` for the issue you are implementing  
10. Related `architecture-decisions/00N-*.md`  
11. `AI-WORKING-JOURNAL.md` — continue the log; do not rewrite history  

### Which spec per area

| Work area | Spec |
| --- | --- |
| Login / register / RBAC | `feature-specs/auth-and-authorization.md` |
| Submit claims | `feature-specs/claim-submission.md` |
| Queue pickup / release / reassign | `feature-specs/claim-assignment.md` |
| Info request, approve/reject, settle | `feature-specs/claim-assessment.md` |
| Withdraw | `feature-specs/claim-withdrawal.md` |
| Uploads | `feature-specs/document-management.md` |
| Manager UI aggregates | `feature-specs/management-dashboard.md` |
| Workload / performance / liability | `feature-specs/reporting-and-liability-exposure.md` |
| Audit trail | `feature-specs/audit-log.md` |

### Commit conventions

See `code-standards.md` § Git. Example: `feat(claims): atomic assign via conditional update`.

### Hard rules for Antigravity

- Follow issues/tickets in **phase order** (1 → 5).  
- Update `progress-tracker.md` every meaningful slice.  
- **Never invent requirements.**  
- Do not add Kafka, Angular, staff-admin screens, or cloud hosting.  
- Do not put real secrets in git; use `.env` from `.env.example`.  
- Keep modular monolith boundaries; no premature microservices.  
- When overriding a **PROPOSED** technical detail, add/amend an ADR and journal entry **before** merging the change mindset into code.
