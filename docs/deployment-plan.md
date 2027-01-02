# Deployment Plan — Render Production Deployment

## 1. Deployed architecture

The application is deployed using Render and managed external services.

| Component | Production service | Purpose |
|---|---|---|
| Frontend | Render | Hosts the React/Vite web application |
| Backend | Render Web Service | Hosts the Spring Boot REST API and background processing components |
| Database | TiDB Cloud | Managed MySQL-compatible database |
| Message broker | CloudAMQP | Managed RabbitMQ broker |
| Transactional email | Brevo | Sends real production email |
| Source and CI | GitHub + GitHub Actions | Source control, pull-request validation and quality checks |

Production URLs:

- Frontend: https://email-notification-frontend.onrender.com
- Backend: https://email-notification-system-zgx5.onrender.com
- Backend health endpoint: https://email-notification-system-zgx5.onrender.com/actuator/health

The local Docker Compose environment is separate. It uses local MySQL, RabbitMQ and Mailpit for development and failure-recovery testing. Do not confuse local Mailpit delivery with production Brevo delivery.

## 2. Configuration and secrets

Configure production values through the Render service environment settings and the corresponding managed-service dashboards. Required settings include:

- Backend database connection details for TiDB Cloud.
- CloudAMQP RabbitMQ connection details and credentials.
- Brevo API credentials and sender configuration.
- JWT signing/verification key configuration and issuer.
- Frontend API base URL pointing to the deployed backend.
- CORS allow-list containing the deployed frontend origin.

Keep credentials, private signing keys and tokens in the hosting provider's secret/environment settings. Never commit them to Git or include them in screenshots, logs or documentation. Rotate any credential that may have been exposed.

## 3. Deployment procedure

1. Make and review changes on a feature branch.
2. Run backend tests and quality checks, and frontend lint, unit tests and production build locally.
3. Open a pull request and wait for the required GitHub Actions checks and SonarCloud quality gate.
4. Merge the approved pull request into the deployment branch.
5. Confirm the Render service is connected to the intended repository and branch.
6. If Auto-Deploy is enabled, wait for Render to deploy the new commit. If it is disabled, start a manual deployment from the Render dashboard.
7. Open the Render deployment/event entry and confirm the deployment reaches **Live**.
8. Check the backend health endpoint.
9. Open the deployed frontend and perform smoke checks:
   - Admin login and dashboard.
   - Template list and backend-rendered preview.
   - Send a controlled test email and confirm `SENT` plus actual inbox receipt.
   - Email history and filters.
   - Admin DLQ page.
   - Responsive layout at mobile and desktop viewports.
10. Review application logs for startup errors, database connection failures, RabbitMQ connection failures and email-provider errors.

The production deployment observed during the January 2, 2027 verification was live at commit `1e29548`.

## 4. Rollback procedure (Render)

Rollback is the recovery action used when a newly deployed application version causes a production problem.

1. Open the Render Dashboard and select the affected service.
2. Open **Events** (or the service's deployment history).
3. Identify the most recent previous deployment that is known to have worked.
4. Confirm the commit/deployment identifier before taking action.
5. Use the **Rollback** control beside that previous successful deployment, if available for the service.
6. Wait for Render to complete the rollback and show the restored deployment as **Live**.
7. Verify the service health endpoint and inspect logs.
8. Run the production smoke checks most relevant to the incident, especially login, database access, RabbitMQ processing and email delivery.
9. Record the incident, failed deployment commit, restored commit and verification outcome.

**Important:** Do not roll back blindly if the new release includes database schema changes or messages that are incompatible with the older application version. Prefer backward-compatible Flyway migrations. Review migration compatibility and queued RabbitMQ messages before restoring an older backend version. Do not attempt to reverse database data changes simply by rolling back the application.

### Rollback verification status

The Render Events page was inspected on January 2, 2027. It showed the current live deployment at commit `1e29548`, earlier successful deployments (including `0fabf64`), and a **Rollback** control beside previous successful deployments.

A rollback was **not executed** because the production application was working correctly. Therefore, the availability of the Render rollback control and the documented procedure are confirmed, but an actual rollback drill remains untested. If a drill is required, perform it in a staging/non-production service first.

## 5. Post-deployment monitoring

After every deployment:

- Confirm Render reports the intended commit as Live.
- Check the backend health endpoint and Render logs.
- Check database and RabbitMQ connectivity.
- Send a controlled test email and verify the final status and inbox receipt.
- Review email history and DLQ status.
- Monitor failed email counts, retry activity and queue backlog.
- Keep the previous known-good deployment identifiable for recovery.

## 6. CI/CD and quality gates

GitHub Actions is used for automated validation. The repository contains workflows for backend quality, pull-request validation, commit-message validation and SonarCloud analysis. The recorded project verification includes backend tests, JaCoCo line coverage enforcement, PIT mutation testing, frontend linting, Vitest, Playwright and production build checks.

Consult the latest GitHub Actions run and SonarCloud project for current results rather than relying only on historical README figures.

## 7. Environment distinction

| Area | Local development/testing | Production |
|---|---|---|
| Frontend/backend | Local Docker Compose | Render |
| Database | Local MySQL container | TiDB Cloud |
| RabbitMQ | Local RabbitMQ container | CloudAMQP |
| Email provider | Mailpit | Brevo |
| Purpose | Development, integration and failure-recovery tests | Real application use and transactional email delivery |

