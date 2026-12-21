# GREENPULSE — Build Smarter. Deploy Greener.

**GREENPULSE** is a sustainability-oriented GreenOps, DevOps Automation, and Carbon Intelligence platform that measures resource utilization across CI/CD pipelines and Docker containers, estimates electricity and CO2e emissions using a documented hardware model, detects waste through a deterministic 10-rule optimization engine, manages carbon-aware deployments via Terraform, and generates auditable CSV and PDF environmental reports.

---

## Table of Contents

1. [Core Capabilities (All 10 Modules)](#core-capabilities)
2. [System Architecture](#system-architecture)
3. [Repository Structure](#repository-structure)
4. [Quick Start (Windows Local Zero-Setup Mode)](#quick-start-windows-local-zero-setup-mode)
5. [Windows Developer Setup (Eclipse IDE, Docker Desktop, Jenkins & Terraform)](#windows-developer-setup)
6. [Docker Compose Deployment (Full Stack with MySQL)](#docker-compose-deployment)
7. [Environment Variables Reference](#environment-variables-reference)
8. [Role-Based Access Control & Seeded Accounts](#role-based-access-control)
9. [Running Automated Tests](#running-automated-tests)
10. [Documentation Index](#documentation-index)

---

## Core Capabilities

| # | Module | Key Capabilities |
|---|--------|------------------|
| 1 | **Command Center** | Real-time KPIs & 7 Recharts analytics charts sourced directly from the backend database (never hardcoded), with Measured vs Estimated badges. |
| 2 | **DevOps Pipeline Monitor** | Jenkins REST API integration & webhook ingestion tracking all 10 CI/CD stages, build duration, CPU/memory, and per-stage energy/carbon estimates. |
| 3 | **Docker Resource Intelligence** | Live Docker Engine API telemetry (CPU, memory, limit, net/block I/O, uptime), idle/over-provisioned detection, and strict server-side safeguard blocking unauthorized production container termination. |
| 4 | **Green Energy & Carbon Engine** | Transparent estimation engine (`kWh = P_avg * hours / 1000`, `gCO2e = kWh * grid_intensity`), configurable CPU/memory coefficients & single-applied PUE, retaining full inputs & methodology version on every record. |
| 5 | **Green Optimization Engine** | Deterministic **Rule-Based** 10-rule engine covering memory, CPU, idle dev containers, dependency caching, Docker layers, redundant CI runs, carbon-aware scheduling, non-prod scaling, and release regressions. Supports Pending / Approved / Rejected states and controlled execution. |
| 6 | **Green Deployment Manager** | Tracks `DEVELOPMENT`, `TESTING`, `STAGING`, and `PRODUCTION` environments, Terraform IaC plans/applies, approval gates, health checks, rollback, and carbon-aware window recommendations (with a mandatory override so urgent/security patches are never delayed). |
| 7 | **Carbon Savings Analytics & Reports** | Workload-normalized before-and-after avoided emissions tracking plus real downloadable **CSV** and **OpenPDF PDF** reports and Slack weekly digests. |
| 8 | **Slack Notification System** | Secure webhook delivery for build success/failure, Docker alerts, optimization events, deployments, rollbacks, and weekly reports, with persisted delivery history. |
| 9 | **Application & Release Comparison** | Version-to-version efficiency comparison with a strict performance/reliability guardrail that refuses to mark a version "greener" if latency or error rate materially degrades. |
| 10 | **Users, Security & Audit** | JWT authentication, BCrypt password hashing, Spring Security RBAC (`ADMINISTRATOR`, `DEVOPS_ENGINEER`, `DEVELOPER`, `SUSTAINABILITY_ANALYST`), input validation, and comprehensive operational audit logging. |

---

## System Architecture

```text
+-----------------------------------------------------------------------------+
|                    GREENPULSE Frontend (React + TypeScript)                 |
|         Tailwind CSS (Dark Charcoal/Forest Green) + Recharts + 10 Pages     |
+-------------------------------------+---------------------------------------+
                                      | REST / JSON (JWT Bearer Auth)
+-------------------------------------v---------------------------------------+
|                GREENPULSE Backend (Java 21 + Spring Boot 3.4)               |
|  +------------------+  +------------------------+  +---------------------+  |
|  | Spring Security  |  | Carbon & Energy Engine |  | Rule-Based 10-Rule  |  |
|  | JWT + RBAC + Log |  | (GP-EST-v1.0 Audit DB) |  | Optimization Engine |  |
|  +------------------+  +------------------------+  +---------------------+  |
|  +------------------+  +------------------------+  +---------------------+  |
|  | Docker Engine    |  | Jenkins 10-Stage Sync  |  | Deployment Manager  |  |
|  | API Client       |  | & Webhook Receiver     |  | + Terraform Runner  |  |
|  +------------------+  +------------------------+  +---------------------+  |
|  +------------------+  +------------------------+  +---------------------+  |
|  | Release Compare  |  | CSV & OpenPDF Reports  |  | Slack Webhook +     |  |
|  | + Perf Guardrail |  | Generator              |  | Prometheus Actuator |  |
|  +------------------+  +------------------------+  +---------------------+  |
+-------------------+-----------------------------------------+---------------+
                    | Spring Data JPA + Flyway                | External APIs
     +--------------v--------------+         +----------------v----------------+
     | MySQL 8.0 (19 Tables)       |         | Docker Engine API / Jenkins /   |
     | (or H2 MySQL-mode for dev)  |         | Terraform CLI / Slack / Grafana |
     +-----------------------------+         +---------------------------------+
```

---

## Repository Structure

```text
Devops/
├── backend/                          # Java 21 + Spring Boot 3.4 REST API & Engines
│   ├── src/main/java/com/greenpulse/
│   │   ├── config/                   # SecurityConfig, JwtService, DataSeeder, Properties
│   │   ├── controller/               # 11 REST Controllers + GlobalExceptionHandler
│   │   ├── dto/                      # Validated Request/Response Records
│   │   ├── model/                    # 19 Normalized JPA Entities + Role Enum
│   │   ├── repository/               # 19 Spring Data JPA Repositories
│   │   └── service/                  # Carbon, Optimization, Docker, Jenkins, Deploy, Reports
│   ├── src/main/resources/
│   │   ├── db/migration/             # Flyway V1__init_schema.sql & V2__seed_reference_data.sql
│   │   ├── application.yml
│   │   ├── application-local.yml     # Zero-setup H2 (MySQL compatibility mode)
│   │   └── application-mysql.yml     # MySQL 8.0 production/Docker profile
│   ├── src/test/java/com/greenpulse/ # JUnit 5 & Spring MockMvc automated test suite
│   ├── Dockerfile                    # Multi-stage Java 21 Alpine container build
│   ├── mvnw / mvnw.cmd               # Maven Wrapper (works without global Maven)
│   └── pom.xml
├── frontend/                         # React 18 + TypeScript + Vite + Tailwind + Recharts
│   ├── src/
│   │   ├── api/client.ts             # JWT-authenticated API & binary download client
│   │   ├── components/               # Layout, StatusBadge
│   │   ├── context/AuthContext.tsx   # Auth & RBAC context
│   │   └── pages/                    # All 10 Enterprise Pages
│   ├── Dockerfile                    # Multi-stage Node 22 + Nginx 1.27 Alpine
│   ├── nginx.conf                    # Reverse proxy for /api and /actuator
│   └── package.json
├── database/
│   └── schema.sql                    # Standalone MySQL 8.0 DDL script (19 tables)
├── terraform/                        # Local Docker IaC + Optional AWS Extension
│   ├── providers.tf
│   ├── variables.tf
│   ├── main.tf
│   ├── outputs.tf
│   ├── terraform.tfvars.example
│   └── cloud-extension-aws/main.tf
├── monitoring/
│   ├── prometheus/prometheus.yml
│   └── grafana/provisioning/datasources/prometheus.yml
├── docs/
│   ├── ARCHITECTURE.md
│   ├── CARBON_METHODOLOGY.md
│   └── LIVE_DEMO_GUIDE.md
├── Dockerfile                        # Root multi-stage backend Dockerfile
├── docker-compose.yml                # Full stack + optional monitoring & Jenkins profiles
├── Jenkinsfile                       # Complete 14-stage GreenOps CI/CD pipeline
├── .env.example                      # Environment variable template
├── .dockerignore
└── .gitignore
```

---

## Quick Start (Windows Local Zero-Setup Mode)

You can run the complete GREENPULSE platform locally on Windows in under 2 minutes without needing paid cloud services or installing global Maven.

### Prerequisites
- **Java 21 JDK** (`java -version`)
- **Node.js 20+** and **npm** (`node -v`)

### 1. Start the Spring Boot Backend
Open PowerShell in the project root:
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
By default, `SPRING_PROFILES_ACTIVE=local` starts an embedded MySQL-compatible H2 database (`./data/greenpulse`), runs Flyway migrations V1 & V2, seeds all 4 role users, runs the Carbon Calculation Engine and 10-Rule Optimization Engine, and exposes the API on **http://localhost:8081** (avoiding conflict with local Jenkins on port 8080).

### 2. Start the React Frontend
Open a second PowerShell terminal in the project root:
```powershell
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173** in your browser and sign in with `admin` / `Admin@123`.

> **Transparency Note:** When Docker Desktop, Jenkins, Terraform, or Slack are not connected locally, GREENPULSE explicitly displays `DISCONNECTED / LOCAL_DEV_MODE` status badges in the UI instead of falsely reporting live connections.

---

## Windows Developer Setup

### A. Importing into Eclipse IDE (Java 21)
1. Install **Eclipse IDE for Enterprise Java and Web Developers** (2024-06 or newer with Java 21 support).
2. Select **File → Import → Maven → Existing Maven Projects**.
3. Browse to `c:\Users\Pranav Kumar\Desktop\Devops\backend` and select `pom.xml`.
4. Ensure Project JDK is set to **JavaSE-21** (`Project → Properties → Java Build Path`).
5. Right-click `GreenPulseApplication.java` → **Run As → Java Application**.

### B. Connecting Live Docker Desktop (Windows)
1. Open **Docker Desktop → Settings → General**.
2. Enable **"Expose daemon on tcp://localhost:2375 without TLS"** (for local workstation development only) and click **Apply & Restart**.
3. In GREENPULSE → **Docker Intelligence**, click **Sync Docker Engine API**. Status switches to **LIVE_DOCKER_API** and live container stats populate automatically.

### C. Running with MySQL + Docker Compose
```powershell
copy .env.example .env
docker compose up -d --build
```
- Frontend UI: **http://localhost:3000**
- Backend API: **http://localhost:8080**
- Prometheus Metrics: **http://localhost:8080/actuator/prometheus**

To also launch optional **Prometheus + Grafana** and local **Jenkins**:
```powershell
docker compose --profile monitoring --profile ci up -d
```
- Prometheus: **http://localhost:9090**
- Grafana: **http://localhost:3001** (`admin` / `greenpulse123`)
- Jenkins: **http://localhost:8085**

### D. Running Jenkins 14-Stage Pipeline
1. In Jenkins (`http://localhost:8085`), create a **Pipeline** job pointing to your GitHub repository containing `Jenkinsfile`.
2. Add a Secret Text credential with ID `greenpulse-slack-webhook` (optional, for Stage 14 Slack alerts).
3. Trigger **Build with Parameters** (`TARGET_ENV=dev`, `URGENT_SECURITY_PATCH=false`).
4. Stage 10 (`Terraform Apply`) automatically executes **only** when files under `terraform/` changed (or `FORCE_TERRAFORM_APPLY=true`).
5. Stage 13 posts build metrics directly to `POST /api/pipelines/webhook/jenkins`.

### E. Provisioning Local Docker Infrastructure with Terraform
```powershell
cd terraform
copy terraform.tfvars.example terraform.tfvars
terraform init
terraform plan
terraform apply
```

---

## Environment Variables Reference

Copy `.env.example` to `.env`. Never commit real secrets.

| Variable | Purpose | Default |
|----------|---------|---------|
| `SPRING_PROFILES_ACTIVE` | `local` (embedded H2 MySQL-mode) or `mysql` | `local` |
| `SPRING_DATASOURCE_URL` | MySQL JDBC connection string | `jdbc:mysql://localhost:3306/greenpulse...` |
| `GREENPULSE_JWT_SECRET` | HMAC-SHA256 signing key (min 32 bytes) | dev key |
| `GREENPULSE_DOCKER_HOST` | Docker Engine REST API endpoint | `http://localhost:2375` |
| `GREENPULSE_JENKINS_URL` | Jenkins server URL | `http://localhost:8085` |
| `GREENPULSE_JENKINS_USERNAME` / `API_TOKEN` | Jenkins API credentials | `admin` / empty |
| `GREENPULSE_SLACK_WEBHOOK_URL` | Slack Incoming Webhook URL | empty (`LOCAL_DEV_LOGGED`) |
| `GREENPULSE_DEFAULT_REGION` | Default grid region code | `IN-SOUTH` |
| `GREENPULSE_DEFAULT_CARBON_INTENSITY` | Fallback carbon intensity (`gCO2e/kWh`) | `708.0` |
| `GREENPULSE_DEFAULT_PUE` | Datacenter Power Usage Effectiveness | `1.58` |

---

## Role-Based Access Control

| Role | Username | Password | Permissions |
|------|----------|----------|-------------|
| `ADMINISTRATOR` | `admin` | `Admin@123` | Full access, user directory, methodology config, audit logs, approvals |
| `DEVOPS_ENGINEER` | `devops` | `Devops@123` | Pipeline sync, container right-sizing, optimization approval/execution, deployments & rollbacks |
| `DEVELOPER` | `developer` | `Dev@1234` | Register apps, record builds/releases, view analytics & recommendations, request non-prod deploys |
| `SUSTAINABILITY_ANALYST` | `analyst` | `Green@123` | Carbon analytics, methodology & grid intensity updates, optimization scans, CSV/PDF reports |

---

## Running Automated Tests

```powershell
# Backend JUnit 5 & Spring Boot MockMvc Integration Tests (9 test scenarios)
cd backend
.\mvnw.cmd test

# Frontend TypeScript Type-Check & Vite Production Build
cd frontend
npm run build
```

---

## Documentation Index

- [System Architecture & Data Flow](docs/ARCHITECTURE.md)
- [Carbon & Energy Estimation Methodology](docs/CARBON_METHODOLOGY.md)
- [End-to-End Live Demonstration Guide](docs/LIVE_DEMO_GUIDE.md)