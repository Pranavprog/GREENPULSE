# GREENPULSE System Architecture

## 1. Architectural Overview

GREENPULSE is built as a modular three-tier GreenOps platform with pluggable DevOps integrations:

1. **Presentation Tier (`frontend/`)**:
   - React 18 + TypeScript + Vite SPA styled with Tailwind CSS in a dark charcoal and forest-green enterprise theme.
   - Recharts interactive visualizations strictly bound to REST API responses from the backend database.
   - Route-level protection via JWT token storage and role-gated action buttons.

2. **Application & Intelligence Tier (`backend/`)**:
   - Java 21 + Spring Boot 3.4 with Spring Security stateless JWT authentication and `@PreAuthorize` method-level RBAC.
   - **Carbon Calculation Engine (`CarbonCalculationService`)**: Converts measured utilization + allocated compute + runtime into documented energy (kWh) and carbon (gCO2e) estimates, storing complete JSON input snapshots.
   - **Rule-Based Optimization Engine (`OptimizationEngineService`)**: Deterministic 10-rule scanner evaluating containers, Jenkins builds, pipeline stages, infrastructure environments, and releases. Enforces a 3-state approval workflow (`PENDING_APPROVAL` → `APPROVED` / `REJECTED`) before executing controlled automation.
   - **Integration Layer**:
     - `DockerIntelligenceService`: REST client to Docker Engine API (`/version`, `/containers/json`, `/containers/{id}/stats?stream=false`) with automatic fallback to clearly labeled `LOCAL_DEV_MODE`.
     - `JenkinsPipelineService`: REST client to Jenkins API + webhook ingestion endpoint (`POST /api/pipelines/webhook/jenkins`) tracking all 10 CI/CD stages.
     - `DeploymentManagerService`: Terraform CLI runner (`terraform validate`/`plan`/`apply`) + carbon-aware deployment window evaluator with mandatory override for urgent/security patches.
     - `SlackNotificationService`: HTTP webhook dispatcher with persisted notification log.
     - `ReportGenerationService`: Server-side RFC-4180 CSV and OpenPDF PDF generator.

3. **Persistence & Observability Tier (`database/`, `monitoring/`)**:
   - Normalized 19-table relational schema managed via Flyway (`V1__init_schema.sql`, `V2__seed_reference_data.sql`) supporting MySQL 8.0 in production/Docker and embedded H2 (MySQL compatibility mode) for zero-setup local development.
   - Spring Boot Actuator + Micrometer Prometheus endpoint (`/actuator/prometheus`) scraped by Prometheus and visualized in Grafana.

## 2. End-to-End Lifecycle Flow

```text
CODE (GitHub)
  -> BUILD & TEST (Jenkins Stages 1-4)
  -> CONTAINERIZE & SCAN (Docker Build + Trivy, Stages 5-7)
  -> PROVISION (Conditional Terraform Plan/Apply, Stages 8-10)
  -> DEPLOY & HEALTH CHECK (Stages 11-12 + Deployment Manager)
  -> MONITOR (Docker Engine API + Resource Metrics)
  -> ESTIMATE CARBON (CarbonCalculationService + Grid Intensity)
  -> OPTIMIZE (10-Rule Optimization Engine + Approval Gate)
  -> VERIFY (Before/After Workload-Normalized Savings + Release Guardrail)
  -> REPORT (CSV / PDF Exports + Slack Weekly Digest + Audit Trail)
```

## 3. Safety & Integrity Guardrails

- **No Production Auto-Termination**: `DockerIntelligenceService` rejects `STOP`/`TERMINATE` on production containers unless `explicitProductionAuthorization=true`, returning HTTP `409 Conflict` and writing a `DENIED` audit entry.
- **No Delayed Security Patches**: `DeploymentManagerService` forces `DEPLOY_IMMEDIATELY` and disables carbon window deferral whenever `urgentOrSecurityPatch=true`.
- **No False "Greener" Regressions**: `ReleaseComparisonService` blocks classifying a lower-resource release as greener when avg/p95 latency degrades by >15%, error rate rises by >0.5 percentage points, or availability drops by >0.2 percentage points.
- **No Fake AI Labels**: Optimization logic is explicitly labeled `RULE_BASED_DETERMINISTIC`.
