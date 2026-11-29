# ADR-005: React instead of the brief’s preferred Angular

- **Status:** Accepted (**CONFIRMED** owner override of brief preference)
- **Date:** 2026-11-29

## Context

The assessment brief states: “Both user types access the same **Angular** application” and lists Angular as the preferred frontend because it is used across both platforms.

The owner’s implementation spec explicitly selects **React + TypeScript + Vite + Tailwind + shadcn/ui + React Router + Axios + TanStack Query**.

## Problem

Record the trade-off honestly and prepare a walkthrough defence so the override is intentional, not accidental non-compliance.

## Options

1. **Follow brief literally — Angular**  
2. **Follow owner confirmation — React**  
3. **Build both** — impossible under 5h cap

## Decision

**Option 2 — React** (owner-confirmed). Treat the brief’s Angular line as the organisational default we knowingly diverge from for this MVP submission, and be ready to explain why.

### Walkthrough defence (use this narrative)

1. **Brief also says** technology beyond the preference line is “all your decisions” and evaluates decision quality under time pressure.  
2. **Productivity under AI + time cap:** owner/developer fluency and the chosen component toolchain (Vite + shadcn + TanStack Query) yield faster vertical slices for three role layouts.  
3. **Same product shape as brief:** still **one SPA** for claimant, officer, and manager — only the framework changes.  
4. **Backend-first prioritisation** remains intact (brief’s scoring guidance).  
5. **Documented override:** this ADR + `AI-WORKING-JOURNAL.md` show we challenged the default rather than ignoring it.

## Consequences

- **+** Aligns implementation workforce (Antigravity) to a single confirmed stack  
- **+** Strong ecosystem fit for JWT SPA + query caching  
- **−** Diverges from stated platform standard (Angular) — must be verbalised in review  
- **−** Do not silently switch back to Angular mid-build without a new ADR
