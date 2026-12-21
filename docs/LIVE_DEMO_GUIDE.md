# GREENPULSE Live Demonstration Guide

Follow this 10-minute scripted walkthrough to demonstrate the complete GREENPULSE lifecycle:
`CODE → BUILD → TEST → CONTAINERIZE → PROVISION → DEPLOY → MONITOR → ESTIMATE CARBON → OPTIMIZE → VERIFY → REPORT`.

---

## Step 1: Launch GREENPULSE Locally
1. Start backend: `cd backend && .\mvnw.cmd spring-boot:run`
2. Start frontend: `cd frontend && npm run dev`
3. Open **http://localhost:5173** and sign in using the **Administrator** quick-fill button (`admin` / `Admin@123`).

## Step 2: Command Center Overview
- Show the **Measured vs Estimated** transparency banner and methodology version (`GP-EST-v1.0`).
- Walk through all live database KPIs and all 7 interactive Recharts charts (Daily Energy, Weekly Carbon, CPU & Memory Trend, Application-Wise Comparison, Monthly Trend, Before vs After Optimization).

## Step 3: DevOps Pipeline Monitor (10-Stage Jenkins Integration)
- Navigate to **Pipeline Monitor**.
- Point out the explicit Jenkins connection status badge (`LIVE` if Jenkins is running, `LOCAL_DEV_MODE` if offline).
- Click **Record Pipeline Run**, uncheck **Cached Dependencies Used**, set duration `300s`, and click **Execute & Calculate Carbon**.
- Click the newly recorded build to inspect all **10 pipeline stages** with individual duration, CPU/memory, and estimated carbon.

## Step 4: Docker Resource Intelligence & Production Safeguard
- Navigate to **Docker Intelligence**.
- Inspect `Student-Service` (2048 MB limit, ~25% utilization, flagged `OVER_PROVISIONED_MEMORY`).
- Click **Test Prod Stop Safeguard** on `Student-Service` (a `PRODUCTION` container): observe the red server-side policy block (`SAFEGUARD BLOCKED`) preventing unauthorized production termination.
- Click **Right-Size Memory Limit** to safely update its limit, or click **Sync Docker Engine API** if Docker Desktop TCP 2375 is enabled.

## Step 5: Carbon Calculation Workbench
- Navigate to **Carbon Analytics**.
- Enter `2 vCPUs`, `50% CPU`, `4 GB RAM`, `3600 seconds`, toggle PUE on/off, and click **Calculate & Persist Estimate**.
- Verify the persisted entry immediately appears in the **Carbon Estimation Ledger** with methodology version and assumptions.

## Step 6: Rule-Based Green Optimization Engine
- Navigate to **Optimization Center**.
- Click **Run 10-Rule Scan** — notice the explicit badge `Engine: Rule-Based (Deterministic)`.
- Filter by `PENDING APPROVAL`, click **Approve** on a non-production recommendation, then click **Execute Optimization**.
- Observe the new entry in **Executed Optimization Outcomes** with workload-normalized Before vs After gCO2e.

## Step 7: Green Deployment Manager & Urgent Security Override
- Navigate to **Deployment Manager**.
- Select an environment in `IN-SOUTH` (`708 gCO2e/kWh`) — observe the amber **Carbon Window Advisory** suggesting the lower-carbon solar window (`485 gCO2e/kWh`).
- Now check **Urgent Fix / Security Patch** — observe the advisory immediately switches to **DEPLOY_IMMEDIATELY** and disables deferral so security patches are never delayed.
- Approve a pending production deployment or test one-click **Rollback**.

## Step 8: Application & Release Comparison (Performance Guardrail)
- Navigate to **App Comparison**.
- First compare `Student-Service v1.0.0` vs `v1.1.0` → Verdict: **CANDIDATE_GREENER_AND_RELIABLE** (lower carbon AND faster latency).
- Next compare `Student-Service v1.1.0` vs `v1.2.0-rc1` → `v1.2.0-rc1` uses lower CPU & memory, **but** latency jumped +107% and error rate spiked to 2.4%. Observe the red **GUARDRAIL TRIGGERED: PERFORMANCE_OR_RELIABILITY_REGRESSION** verdict refusing to classify it as greener.

## Step 9: Sustainability Reports & Governance
- Navigate to **Reports** → click **Download PDF Report**, **Download CSV Dataset**, and **Dispatch Weekly Slack Digest**.
- Navigate to **Settings & Integrations** → test integration connectivity, inspect the **Slack Notification History**, and verify every action from Steps 1–9 was recorded in the **Security & Operations Audit Trail**.
