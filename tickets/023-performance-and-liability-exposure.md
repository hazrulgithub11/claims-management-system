# 023 — Performance and liability exposure

- **Phase:** 2
- **Labels:** `phase:2`, `area:backend`, `area:management`, `area:reporting`, `size:M`
- **Depends on:** [021](021-settle.md), [022](022-management-dashboard-and-workload.md)
- **Spec / design:** [feature-specs/reporting-and-liability-exposure.md](../feature-specs/reporting-and-liability-exposure.md)

## Goal
Expose team performance and liability exposure using the formulas in the reporting spec.

## Acceptance criteria
- [ ] `GET /api/management/liability-exposure` (MANAGER) with `groupBy` = none | market | claimType; per currency; formulas exactly as spec §3.
- [ ] `GET /api/management/performance` (MANAGER, OFFICER read-only) with `from`/`to`; counts by actual decision maker; processing times null when no data.
- [ ] `dashboard.liabilitySummary` reuses the same query.
- [ ] Fixture-based tests assert exact numbers (spec AC 1–7); money as `BigDecimal`.

## Done when
- [ ] All acceptance criteria above are checked and covered by tests or a recorded manual check.
- [ ] Definition of Done in [code-standards.md §9](../code-standards.md#9-definition-of-done-per-ticket) is met.
- [ ] [progress-tracker.md](../progress-tracker.md) updated; commit references this ticket.
