# Feature Specifications

One spec per feature. Read the relevant spec **before** working on a ticket. Labels: CONFIRMED / PROPOSED / OPEN QUESTION (IDs `OQ-xx` are defined in [progress-tracker.md](../progress-tracker.md#outstanding-decisions--open-questions)).

Shared rules that every spec relies on (not repeated in each spec):
- Lifecycle transition table: [architecture.md §7](../architecture.md#7-claim-lifecycle)
- Error format (RFC 9457 ProblemDetail, `code` field), pagination and status-code conventions: [architecture.md §8.1](../architecture.md#81-conventions-proposed)
- Authorization layers and "404 for other claimant's claim / 403 for other officer's claim": [architecture.md §6.1](../architecture.md#61-three-layers-of-authorization-confirmed-that-it-is-server-side-layering-proposed)
- Audit action names: [audit-log.md](audit-log.md)

| Spec | Tickets |
|---|---|
| [auth-and-authorization.md](auth-and-authorization.md) | 004, 007, 008, 025, 026 |
| [claim-submission.md](claim-submission.md) | 010, 011, 012, 027 |
| [claim-assignment.md](claim-assignment.md) | 014, 015, 016, 017, 029, 031 |
| [claim-assessment.md](claim-assessment.md) | 019, 020, 021, 028, 030, 031 |
| [claim-withdrawal.md](claim-withdrawal.md) | 013, 028 |
| [document-management.md](document-management.md) | 018, 028, 030 |
| [management-dashboard.md](management-dashboard.md) | 022, 031, 032 |
| [reporting-and-liability-exposure.md](reporting-and-liability-exposure.md) | 023, 032 |
| [audit-log.md](audit-log.md) | 009, 024 |

Common DTO used by several specs — `ClaimDetailResponse` (defined once here):
```json
{
  "id": 42,
  "claimReference": "CLM-2026-000042",
  "claimType": "MOTOR",
  "market": "XX",
  "currency": "XXX",
  "status": "UNDER_REVIEW",
  "incidentDate": "2026-11-20",
  "incidentDescription": "Rear-ended at traffic lights.",
  "estimatedLoss": "4500.00",
  "settlementAmount": null,
  "claimant": { "id": 7, "name": "Demo Claimant" },
  "currentOfficer": { "id": 3, "name": "Officer One" },
  "withdrawalReason": null,
  "withdrawnAt": null,
  "settledAt": null,
  "openInformationRequest": null,
  "decision": null,
  "allowedActions": ["REQUEST_INFORMATION", "APPROVE", "REJECT", "RELEASE"],
  "createdAt": "2026-11-21T02:15:00Z",
  "updatedAt": "2026-11-22T08:00:00Z"
}
```
- Money is serialised as a **string** with 2 decimals to avoid floating-point loss in JavaScript. (PROPOSED)
- `currentOfficer` is `null` when unassigned. For a CLAIMANT caller it is returned as `{ "id": null, "name": "Claims officer" }` when assigned (OQ-10).
- `allowedActions` is computed by the backend for the **current user** from the transition table + role + ownership, so the frontend shows only valid buttons. The backend still re-checks on every action. (PROPOSED)
- `ClaimSummaryResponse` (lists) = `id, claimReference, claimType, market, currency, status, incidentDate, estimatedLoss, settlementAmount, claimantName (staff only), currentOfficerName (staff only), createdAt, updatedAt`.
