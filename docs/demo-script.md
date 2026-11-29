# Demo Script — Claims Management Platform

Step-by-step local walkthrough covering all three roles (**Claimant**, **Claims Officer**, **Manager**), concurrency, lifecycle guards, document handling, audit trail, reporting, and API documentation.

---

## 1. Prerequisites & Clean Startup

Ensure Docker, Java 21 (Temurin), and Node.js 24 LTS are installed.

```bash
# 1. Configure local environment (never commit .env)
cp .env.example .env
# Edit .env:
#   - Set POSTGRES_PASSWORD & SPRING_DATASOURCE_PASSWORD (matching)
#   - Set APP_JWT_SECRET (e.g. openssl rand -base64 48)
#   - Set SEED_MANAGER_PASSWORD, SEED_OFFICER1_PASSWORD, SEED_OFFICER2_PASSWORD
#   - Optional: set APP_SEED_DEMO_DATA=true and SEED_DEMO_CLAIMANT_PASSWORD to pre-populate 6 claims across statuses
#   - Note: if a local PostgreSQL already listens on 5432, set POSTGRES_PORT=5433 and update SPRING_DATASOURCE_URL accordingly.

# 2. Start PostgreSQL 17 (fresh DB if resetting: docker compose down -v)
docker compose up -d postgres --wait
docker compose ps   # verify status is (healthy)

# 3. Start Backend (http://localhost:8080)
cd backend
set -a; source ../.env; set +a
./mvnw spring-boot:run
# Verify: curl http://localhost:8080/actuator/health -> {"status":"UP"}
# Dev OpenAPI UI: http://localhost:8080/swagger-ui.html

# 4. Start Frontend (http://localhost:5173, proxies /api -> :8080)
cd ../frontend
npm install
npm run dev
```

---

## 2. Walkthrough Flows

### Flow A — Claimant Registration, Submission & Document Upload
1. Open `http://localhost:5173` → redirected to `/login`.
2. Click **Create an account** (`/register`). Register a new claimant (e.g. `Aisha Rahman`, `aisha@example.test`, password ≥ 8 chars).
   - *Point out:* Registration only creates `CLAIMANT` accounts (any injected `role` field is ignored server-side); BCrypt hashes the password; `USER_REGISTERED` audit row is recorded; the user is logged in and redirected to `/claimant`.
3. Click **Submit Claim** (`/claimant/claims/new`):
   - Choose `MOTOR` and select a market from the `GET /api/config/markets` dropdown → notice the currency badge updates automatically (OQ-05/OQ-06).
   - Enter a past/today incident date, estimated loss (e.g. `3250.00`), description, and attach a sample PDF/PNG/JPEG (≤ 10 MB).
   - Submit → redirected to `/claimant/claims/:id`.
   - *Point out:* Status is `PENDING_ASSIGNMENT`, reference is `CLM-YYYY-NNNNNN`, uploaded file is downloadable via authenticated blob stream (`X-Content-Type-Options: nosniff`), and **Withdraw Claim** is visible because `allowedActions` includes `WITHDRAW`.

### Flow B — Claimant Withdrawal (Pending vs Assigned)
1. Submit a second claim (`PROPERTY`, estimated loss `800.00`) while still signed in as the claimant.
2. Open it and click **Withdraw Claim** → enter a mandatory reason (≥ 5 chars) → confirm.
   - *Point out:* Status becomes `WITHDRAWN` (terminal), reason and timestamp appear on the detail card & timeline, and action buttons disappear.

### Flow C — Shared Queue & Concurrent Pickup (Atomic Assignment)
1. Open **two separate browser windows** (or one normal + one incognito window) at `http://localhost:5173/login`.
   - Window 1: sign in as **Officer 1** (`SEED_OFFICER1_EMAIL`).
   - Window 2: sign in as **Officer 2** (`SEED_OFFICER2_EMAIL`).
2. Both officers open **Shared Queue** (`/officer/queue`) → both see the exact same oldest-first `PENDING_ASSIGNMENT` queue (including Aisha's `MOTOR` claim, excluding the `WITHDRAWN` claim).
3. Click **Pick up** on Aisha's claim in Window 1, then immediately click **Pick up** on the same claim in Window 2 (or demonstrate the automated 2-thread race in `ConcurrentPickupIT.onlyOneOfTwoConcurrentPickupsSucceeds`):
   - Winner gets `200 OK` and lands on `/officer/claims/:id` (`UNDER_REVIEW`).
   - Loser gets `409 Conflict` (`code: CLAIM_ALREADY_ASSIGNED`) with a clear toast and the queue refreshes automatically.
   - *Explain:* ADR-0005 single conditional `UPDATE claims ... WHERE id=:id AND status='PENDING_ASSIGNMENT'` + PostgreSQL partial unique index `uq_claim_assignments_claim_id_active`.
4. *Freshness check (Ticket 034):* If the claimant still has the claim detail tab open, within 30 seconds (or on window focus) it automatically refreshes to `UNDER_REVIEW` with **Withdraw Claim** removed, and the timeline shows *"A claims officer started reviewing your claim"* with the officer's name masked as **"Claims officer"** (OQ-10).

### Flow D — Release Back to Queue & Assignment History
1. On `/officer/claims/:id` (as the assigned officer), click **Release to Queue** → enter a mandatory reason (e.g. *"Requires specialist motor assessor"*).
2. Confirm → status returns to `PENDING_ASSIGNMENT`, `currentOfficer` clears, and the claim reappears in `/officer/queue`.
3. Have **Officer 2** pick up the claim from `/officer/queue`.
4. Scroll to **Assignment History** on `/officer/claims/:id` → shows both Officer 2's `ACTIVE` assignment and Officer 1's `RELEASED` record with timestamp and reason.
   - *Contrast with Claimant view:* The claimant's timeline shows *"Your claim is waiting for an officer"* with the release reason hidden (OQ-10).

### Flow E — Information Request & Claimant Response Loop
1. As **Officer 2**, click **Request Information** → enter a question (e.g. *"Please upload the repair workshop invoice."*).
   - Status moves to `INFORMATION_REQUESTED`. Notice the officer cannot approve, reject, or release while waiting for information (OQ-03).
2. Switch to the **Claimant** window (`/claimant` → Action Needed banner → claim detail):
   - Open information request is highlighted at the top.
   - Reply with text and attach/link a supporting PDF → submit.
   - Status automatically returns to `UNDER_REVIEW`, request becomes `RESPONDED`, and the linked document appears under both Documents and Information Requests.

### Flow F — Manager Reassignment & Override Decision
1. Sign in as **Manager** (`SEED_MANAGER_EMAIL`) → lands on `/manager` (**Dashboard**).
2. Open **All Claims** (`/manager/claims`), search by reference or claimant name, and open Aisha's claim (`/manager/claims/:id`):
   - Notice Manager sees **Reassign**, **Approve**, and **Reject**, and does **not** see Request Information or Settle (`project-overview.md §4.3`).
   - Click **Reassign** → pick **Officer 1** (active claim count shown per officer) + mandatory reason → submit.
   - Assignment History records Officer 2 (`REASSIGNED`) and Officer 1 (`ACTIVE`, `assignedBy: Claims Manager`); claimant's timeline hides `CLAIM_REASSIGNED` (OQ-10).
3. *(Optional Manager Override demo):* Have Officer 1 request info on another claim (`INFORMATION_REQUESTED`), then as Manager open that claim and click **Reject** (mandatory reason) or **Approve** → notice the override banner explaining the open info request will be `CLOSED` (OQ-01) and `decidedByRole: MANAGER` is recorded.

### Flow G — Approval & Settlement
1. As **Officer 1**, open Aisha's claim (`/officer/claims/:id`), click **Approve**, enter settlement amount `2950.00` and optional note → submit.
   - Status becomes `APPROVED`; fixed settlement amount `2950.00` is recorded (OQ-02).
2. Click **Settle** → review the fixed approved settlement amount → confirm.
   - Status becomes `SETTLED` (terminal), `settledAt` is set, active assignment is marked `COMPLETED`, and `CLAIM_SETTLED` is written to the audit log in the same transaction.

### Flow H — Real-Time Reports & Liability Exposure
1. As **Manager**:
   - **Dashboard (`/manager`):** Live DB counts across all 7 statuses, `MOTOR` vs `PROPERTY`, oldest pending claim age, and per-currency outstanding liability summary.
   - **Workload (`/manager/workload`):** Pending queue count + every active officer's active claim breakdown (including officers with 0 claims).
   - **Performance (`/manager/performance`):** Decisions by actual decision maker (officers & managers), settled counts, release counts, and average handling / time-to-decision hours (`—` when no data, never fabricated) with UTC `from`/`to` date filtering.
   - **Liability Exposure (`/manager/liability`):** Strictly separated **per currency** (no FX mixing, OQ-06): Open Estimated Exposure + Approved Not Settled = Total Outstanding Exposure, plus Total Settled (`WITHDRAWN` and `REJECTED` excluded, OQ-14). Toggle `Group by: Market` and `Claim Type`.
2. As **Officer 1**:
   - Open **Team (`/officer/team`)** → read-only **Workload** and **Performance** tabs (OQ-04). Attempting `/manager` or `/manager/liability` redirects away in UI and returns `403 FORBIDDEN` on the API.

### Flow I — Dev OpenAPI & Automated Test Suite
1. Visit `http://localhost:8080/swagger-ui.html` (enabled in `dev` profile only; disabled/blocked in non-dev profiles).
2. Run the full verification suite:
   ```bash
   cd backend && ./mvnw verify           # 352 tests (280 unit/slice + 72 Testcontainers PostgreSQL 17 ITs, incl. all 12 mandatory tests)
   cd ../frontend && npm run build && npm run lint
   ```

---

## 3. Walkthrough Design Talking Points
- **Modular monolith vs microservices:** [ADR-0001](../architecture-decisions/ADR-0001-modular-monolith.md) — 9 clean business packages with application-service boundaries, ready to split if needed.
- **REST-only vs Kafka:** [ADR-0007](../architecture-decisions/ADR-0007-rest-only-no-kafka.md) — synchronous transactions for atomicity & audit; 30s polling + focus refetch for UI freshness; transactional outbox + Kafka path documented for future scale.
- **React vs Angular:** [ADR-0006](../architecture-decisions/ADR-0006-react-instead-of-angular.md) — single app with 3 role layouts, server-driven `allowedActions`.
- **Concurrency & state safety:** [ADR-0005](../architecture-decisions/ADR-0005-atomic-claim-assignment.md) (conditional UPDATE + partial unique index + `@Version`), [ADR-0011](../architecture-decisions/ADR-0011-claim-state-machine-in-domain.md) (domain transition table), [ADR-0012](../architecture-decisions/ADR-0012-audit-log-same-transaction.md) (same-transaction append-only audit).
- **Additional walkthrough Q&A:** [architecture.md §12](../architecture.md#12-answers-to-the-briefs-design-questions-for-the-walkthrough).
