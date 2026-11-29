# Implementation tickets

Ordered by phase for Antigravity / implementers. Each ticket is independently verifiable and links a feature spec (or architecture ADR for foundation).

## GitHub issues

Created on `hazrulgithub11/claims-management-system` (label `enhancement`; custom `phase-*` / `area-*` labels **could not be created** — HTTP 403 on label API). Phase/area are encoded in issue titles instead.

| Order | Ticket file | GitHub | Title |
| ---: | --- | --- | --- |
| — | — | [#1](https://github.com/hazrulgithub11/claims-management-system/issues/1) | **Ignore** — permission probe |
| — | — | [#2](https://github.com/hazrulgithub11/claims-management-system/issues/2) | **Ignore** — incomplete draft |
| 1 | [001](001-phase1-scaffold.md) | [#14](https://github.com/hazrulgithub11/claims-management-system/issues/14) | Scaffold Boot + React + Compose |
| 2 | [002](002-phase1-flyway-seed.md) | [#3](https://github.com/hazrulgithub11/claims-management-system/issues/3) | Flyway schema + seed staff |
| 3 | [003](003-phase2-auth.md) | [#4](https://github.com/hazrulgithub11/claims-management-system/issues/4) | Auth JWT RBAC |
| 4 | [004](004-phase2-claim-submission.md) | [#5](https://github.com/hazrulgithub11/claims-management-system/issues/5) | Claim submission |
| 5 | [005](005-phase2-atomic-assign.md) | [#6](https://github.com/hazrulgithub11/claims-management-system/issues/6) | Queue + atomic pickup |
| 6 | [006](006-phase2-release-reassign.md) | [#7](https://github.com/hazrulgithub11/claims-management-system/issues/7) | Release + reassign |
| 7 | [007](007-phase2-info-request.md) | [#8](https://github.com/hazrulgithub11/claims-management-system/issues/8) | Info request/response |
| 8 | [008](008-phase2-approve-reject-settle.md) | [#9](https://github.com/hazrulgithub11/claims-management-system/issues/9) | Approve/reject/settle |
| 9 | [009](009-phase2-withdrawal.md) | [#10](https://github.com/hazrulgithub11/claims-management-system/issues/10) | Withdrawal |
| 10 | [010](010-phase2-documents.md) | [#11](https://github.com/hazrulgithub11/claims-management-system/issues/11) | Documents |
| 11 | [011](011-phase2-audit.md) | [#12](https://github.com/hazrulgithub11/claims-management-system/issues/12) | Audit writes |
| 12 | [012](012-phase2-reporting.md) | [#13](https://github.com/hazrulgithub11/claims-management-system/issues/13) | Reporting APIs |
| 13 | [013](013-phase3-frontend-auth.md) | [#15](https://github.com/hazrulgithub11/claims-management-system/issues/15) | Frontend auth/layouts |
| 14 | [014](014-phase3-frontend-claimant.md) | [#16](https://github.com/hazrulgithub11/claims-management-system/issues/16) | Frontend claimant |
| 15 | [015](015-phase3-frontend-officer.md) | [#17](https://github.com/hazrulgithub11/claims-management-system/issues/17) | Frontend officer |
| 16 | [016](016-phase3-frontend-manager.md) | [#18](https://github.com/hazrulgithub11/claims-management-system/issues/18) | Frontend manager |
| 17 | [017](017-phase4-integration.md) | [#19](https://github.com/hazrulgithub11/claims-management-system/issues/19) | E2E integration |
| 18 | [018](018-phase5-verification.md) | [#20](https://github.com/hazrulgithub11/claims-management-system/issues/20) | Mandatory tests |

Work **in order 1→18**. Do not invent requirements outside linked specs.
