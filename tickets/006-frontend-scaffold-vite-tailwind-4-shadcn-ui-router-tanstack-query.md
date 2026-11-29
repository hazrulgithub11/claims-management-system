# 006 — Frontend scaffold (Vite, Tailwind 4, shadcn/ui, router, TanStack Query)

- **Phase:** 1
- **Labels:** `phase:1`, `area:frontend`, `area:infra`, `size:M`
- **Depends on:** [001](001-repo-skeleton-and-docker-compose-postgresql.md)
- **Spec / design:** [architecture.md](../architecture.md) §1.2, §4; [code-standards.md](../code-standards.md) §3

## Goal
Create the React app skeleton with the confirmed libraries and folder structure.

## Acceptance criteria
- [ ] `npm create vite@latest frontend` with React + TypeScript; Node 24 LTS.
- [ ] Tailwind 4 via `@tailwindcss/vite`; `src/index.css` starts with `@import "tailwindcss";`.
- [ ] `@/*` path alias in `tsconfig.json`, `tsconfig.app.json`, `vite.config.ts`; `npx shadcn@latest init` done; components added: button, card, input, label, textarea, select, table, badge, dialog, alert-dialog, form, sonner, skeleton, tabs, dropdown-menu.
- [ ] Installed: `react-router` (v8), `@tanstack/react-query` (v5), `axios`, `react-hook-form`, `zod`, `@hookform/resolvers`.
- [ ] Folder structure exactly as architecture.md §4 (`app/router.tsx`, `app/providers.tsx`, `features/*`, `layouts/*`, `components/`, `lib/api.ts`).
- [ ] Vite dev proxy: `/api` → `http://localhost:8080`.
- [ ] `lib/api.ts` Axios instance (`baseURL` from `VITE_API_BASE_URL` default `/api`) with a `parseProblem()` helper.
- [ ] `npm run build` and `npm run lint` pass; `npm run dev` shows a placeholder home page with neutral styling (no brand).

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
