# Growfin Email Notification System

A centralized, asynchronous email notification platform built using **Java 17, Spring Boot, React, TypeScript, MySQL and RabbitMQ**.

The system provides reliable transactional email processing through REST APIs, background workers, reusable templates, automatic retries, Dead Letter Queue (DLQ) management and an AI-assisted Mail Assistant.

## Live Application

| Component | URL |
|---|---|
| Frontend | https://email-notification-frontend.onrender.com |
| Backend | https://email-notification-system-zgx5.onrender.com |
| Backend Health | https://email-notification-system-zgx5.onrender.com/actuator/health |

The application is deployed on Render. The backend uses managed database and messaging services, with Brevo for transactional email delivery.

## Project Overview

The Email Notification System provides a centralized service for applications to send transactional emails such as order confirmations, OTP notifications and password resets.

Applications submit email requests through REST APIs. The backend validates requests, stores email records and outbox events, and publishes events to RabbitMQ. Background workers process queued emails and send them through the configured email provider.

The system also supports email tracking, retry handling, failure recovery, DLQ replay and delivery analytics.

## Implemented Features

### Backend

- Centralized REST API for transactional email submission.
- Asynchronous email processing using RabbitMQ.
- Transactional Outbox Pattern for reliable event publishing.
- JWT-based authentication and role-based authorization.
- Owner-aware email access and operations.
- Reusable email templates with dynamic variables.
- Backend-powered email preview and validation.
- Email history, status tracking and detailed email inspection.
- Cursor-based pagination and filtering.
- Automatic retry handling with a configurable retry limit.
- Dead Letter Queue for messages that exhaust retries.
- DLQ replay with concurrency protection and audit records.
- Email state transition auditing and cancellation.
- Sent email content immutability.
- Analytics summary and daily delivery statistics.
- Brevo integration for actual transactional email delivery.

### Frontend

- Dashboard with email delivery analytics.
- Template listing, creation, editing and deletion.
- Dynamic template variable detection.
- Backend-rendered email preview.
- Email submission with explicit confirmation.
- Email history with filters, cursor pagination and detail views.
- Email cancellation and manual retry workflows.
- ADMIN-only Dead Letter Queue inspection and replay.
- Intent-based Mail Assistant supporting text and voice interactions.
- Mail Assistant capabilities:
  - Search email history.
  - Answer email delivery analytics questions.
  - Prepare and preview email drafts.
  - Send emails only after explicit confirmation.
- Responsive layouts for mobile, tablet and desktop.

## Email Processing Architecture

The application follows an asynchronous Producer–Consumer architecture.

1. A client submits an email request to the Spring Boot API.
2. The backend validates the request and stores the email record and outbox event in one database transaction.
3. The Outbox Publisher publishes pending events to RabbitMQ.
4. The background worker consumes the email event.
5. The configured email provider sends the email.
6. The application updates the delivery status and email history.

When delivery fails, the retry mechanism schedules another attempt. After the configured retry limit is exhausted, the message is recorded in the Dead Letter Queue.

Administrators can inspect failed messages and replay eligible records. Replay requests and their outcomes are stored in audit records.

## Technology Stack

| Category | Technologies |
|---|---|
| Backend | Java 17, Spring Boot, Spring Data JPA, Spring Security |
| Frontend | React, TypeScript, Vite, Mantine |
| Database | MySQL, TiDB Cloud |
| Messaging | RabbitMQ, CloudAMQP |
| Email Providers | Brevo, Mailpit |
| Authentication | JWT, RS256 |
| Testing | JUnit 5, Mockito, Vitest, Playwright |
| Code Quality | JaCoCo, PIT Mutation Testing, Oxlint, SonarCloud |
| DevOps | Docker, Docker Compose, GitHub Actions |
| Deployment | Render |

## Project Structure

```text
Email-Notification-System/
│
├── backend/
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   ├── pom.xml
│   └── mvnw
│
├── frontend/
│   ├── src/
│   ├── e2e/
│   ├── package.json
│   └── playwright.config.ts
│
├── docs/
├── scripts/
├── performance-results/
├── .github/
│
├── PERFORMANCE_REPORT.md
├── AI_LOG.md
├── docker-compose.yml
└── README.md
```

## Running the Project Locally

### Prerequisites

- Java 17
- Docker Desktop
- Node.js and npm
- Git

### 1. Configure Environment

Create a local `.env` file with the required database configuration.

Ensure the backend signing keys are available in the configured local secrets directory.

Never commit database passwords, API keys, JWT private keys or other secrets.

### 2. Start Docker Services

From the project root:

```powershell
docker compose up --build -d
```

Check the running containers:

```powershell
docker compose ps
```

### 3. Access the Application

| Service | Local URL |
|---|---|
| Frontend | http://localhost:3000 |
| Backend | http://localhost:8082 |
| Backend Health | http://localhost:8082/actuator/health |
| RabbitMQ Management | http://localhost:15672 |
| Mailpit | http://localhost:8025 |
| MySQL | localhost:3307 |

The local environment uses Mailpit for email testing. The deployed environment uses Brevo for actual email delivery.

## Backend Testing

From the project root:

```powershell
cd backend
.\mvnw.cmd clean verify
```

Run mutation testing:

```powershell
.\mvnw.cmd pitest:mutationCoverage
```

### Verified Backend Quality Results

- Backend test suite: 191 tests passed in the recorded verification.
- JaCoCo: 80% line coverage requirement passed.
- PIT mutation coverage: 91%.
- Mutations killed: 260 out of 287.

## Frontend Testing

From the project root:

```powershell
cd frontend
npm ci
```

Run linting:

```powershell
npm run lint
```

Run unit tests:

```powershell
npm test
```

Create a production build:

```powershell
npm run build
```

Run Playwright end-to-end tests:

```powershell
npx playwright test --workers=1
```

### Verified Frontend Results

- ESLint/Oxlint: 65 files checked, zero warnings and zero errors.
- Vitest: 64 tests passed across 14 test files.
- Playwright: 6 end-to-end tests passed in each of 3 consecutive runs.
- Total consecutive successful E2E executions: 18.
- TypeScript compilation and Vite production build completed successfully.

## Performance Testing

The backend was tested locally against a database containing 100,000 seeded email records.

### Verified Performance Results

| Scenario | Requests | Successful | Failed |
|---|---:|---:|---:|
| Baseline | 110 | 110 | 0 |
| Concurrent — 5 workers | 110 | 110 | 0 |
| Concurrent — 10 workers | 220 | 220 | 0 |

Additional measurements:

- Five-worker approximate throughput: 5.87 requests/second.
- Ten-worker approximate throughput: 4.68 requests/second.
- Tested scenarios included cursor pagination, filtering, email detail lookup and analytics APIs.
- Concurrent performance tests used GET requests only and did not send emails or modify database records.
- Database verification confirmed 100,000 seeded records.

These are local benchmark results, not production capacity guarantees. Throughput includes PowerShell job startup overhead, and scenarios ran in sequential batches.

Detailed results are available in [PERFORMANCE_REPORT.md](PERFORMANCE_REPORT.md).

## Failure Recovery and DLQ Verification

The retry and failure-recovery workflow was tested using the local Docker environment.

Verified scenarios:

- Deliberately unavailable local Mailpit provider.
- Automatic delivery failure and retry handling.
- Retry exhaustion and DLQ record creation.
- DLQ replay through the application.
- Successful delivery after restoring Mailpit.
- Replay audit persistence in MySQL.
- Email status updated to `SENT` after successful replay.

A replay test was confirmed with a `SUCCESS` audit record and a delivered email in Mailpit.

## Documentation

- [Requirements](docs/requirements.md)
- [System Design](docs/design.md)
- [Learning Map](docs/learning-map.md)
- [Deployment Plan](docs/deployment-plan.md)
- [Performance Report](PERFORMANCE_REPORT.md)
- [AI-Assisted Development Log](AI_LOG.md)
- [Frontend Documentation](frontend/README.md)

## Production Deployment and Smoke Verification

The application is deployed on Render. The production backend deployment visible in Render Events was live on **January 2, 2027**, at commit `1e29548`. The frontend and backend production URLs are listed above.

Production smoke checks completed:

- Admin login and dashboard loading.
- Template listing, creation, placeholder detection, backend-rendered preview, editing and deletion of a temporary test template.
- Email submission and processing status transition from `PROCESSING` to `SENT`.
- Actual receipt of a test email in the recipient's inbox.
- Email history listing and recipient/status filtering.
- Admin DLQ page loading and the empty-state display.
- Mobile viewport checks at 412 × 924 for Dashboard, Templates, Send Email, Email History, Mail Assistant and DLQ.

The production DLQ was empty during the check. Failure/retry exhaustion and DLQ replay were verified separately in the local Docker environment; no artificial failure was introduced in production.

The Render dashboard showed earlier successful deployments and a rollback control for previous deployments. **A production rollback was not executed**, to avoid disrupting the working application. The documented rollback procedure is in [docs/deployment-plan.md](docs/deployment-plan.md).

Previously recorded automated quality results:

- Backend: 191 tests passed; JaCoCo 80% line-coverage requirement passed; PIT mutation coverage 91% (260 of 287 mutations killed).
- Frontend: 64 Vitest tests passed across 14 test files; 6 Playwright E2E tests passed in each of 3 consecutive runs (18 successful executions); TypeScript/Vite production build succeeded.
- CI workflows and SonarCloud quality-gate checks were previously reported as passing for the merged pull request. See the GitHub Actions run history for the authoritative current status.

Local performance benchmarks and local Docker failure-recovery results are documented separately and should not be interpreted as production capacity tests.

## Project Status

Core implementation, deployment and the production smoke checks listed above are complete. Remaining operational/documentation work is to keep deployment notes current and, if required, perform a controlled rollback drill in a non-production environment. A production rollback has not been tested.

## Author

Developed as part of the **Growfin Internship Capstone Project**.
