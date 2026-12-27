# Email Notification System — Requirements

## 1. Purpose
Build a central transactional email service for applications that need to send order confirmations, OTPs, password resets and similar messages. The caller should receive an acceptance response without waiting for SMTP delivery. Every email must have a searchable history record.

## 2. Scope classification

### 2.1 Mandatory capstone scope
- Email trigger API returning `202 Accepted` and an email ID with `QUEUED` status.
- Email template CRUD, placeholder detection, preview and test-send.
- Asynchronous delivery using RabbitMQ.
- Background consumer, provider abstraction, retry handling and final status updates.
- Searchable, paginated email history and email details.
- JWT authentication for all endpoints except `/actuator/health`.
- Four React screens: dashboard, template editor, send-test email and history.
- JSON error responses through a global exception handler.
- 100,000+ seeded email-message records spanning the last 90 days.
- Backend line coverage of at least 80%; PIT mutation score of at least 60% on the service layer.
- API integration tests, key-flow and history-filter E2E tests; E2E must pass three consecutive runs without fixed sleeps.
- Docker Compose, README, design documentation and AWS deployment/rollback plan.

### 2.2 Confirmed project additions
- Mail Assistant: voice-based email composition, email-history search and delivery-statistics questions.
- GitHub Actions as the Jenkinsfile replacement, confirmed by the mentor.
- SonarQube quality analysis and Quality Gate.

### 2.3 Selected stretch item
**Dead Letter Queue (DLQ) with UI replay.** After the configured retry policy is exhausted, failed messages are routed to a DLQ. An authenticated, authorised operator can inspect the failure and request replay through the UI. Replay must be auditable and must not silently create duplicate sends.

## 3. Functional requirements

### 3.1 Email templates
- Create, list, retrieve, update and delete templates.
- Template name is unique.
- Subject and HTML body may contain placeholders such as `{{name}}`.
- Preview renders a template with sample variables and sends nothing.
- Missing variables return HTTP 400 and identify the missing names.
- Variable values inserted into HTML are escaped.
- A template associated with sent emails cannot be deleted; return HTTP 409. Editing remains allowed.

### 3.2 Trigger and delivery
- `POST /api/emails` accepts template name, recipient and variables.
- Validate email address, template existence and required variables.
- Persist the email and return `202 Accepted` quickly with `{ "id": ..., "status": "QUEUED" }`.
- Publish a job to RabbitMQ and process it asynchronously.
- Consumer loads/renders the template and sends through `MailProvider`.
- On success, set status `SENT` and populate `sent_at`.
- On failure, record the error and attempt count; retry only up to a configured limit, then mark `FAILED` and route to the DLQ.
- Handle redelivery and replay safely. Do not claim exactly-once SMTP delivery.

### 3.3 History and dashboard
- `GET /api/emails` supports status, recipient and date-range filters, pagination and newest-first ordering.
- `GET /api/emails/{id}` returns rendered content, attempts and last error.
- Dashboard shows sent/queued/failed counts for today and the last seven days, latest 20 emails and prominent failures.
- Test-send endpoint returns `202 Accepted`.

### 3.4 Mail Assistant
- Browser speech recognition captures voice requests; text-to-speech reads responses.
- Recognise compose, history-search and delivery-statistics intents.
- Ask for missing compose details, validate, read back a summary and require explicit confirmation before sending.
- Translate history requests into safe filters and reuse the email-history API.
- Obtain statistics from actual backend data; never invent counts.
- Provide normal text interaction if microphone permission or speech recognition is unavailable.

## 4. API contract checklist

| Method | Endpoint | Success | Purpose |
|---|---|---:|---|
| POST | `/api/emails` | 202 | Trigger email |
| GET | `/api/emails` | 200 | Filtered/paginated history |
| GET | `/api/emails/{id}` | 200 | Email details |
| GET | `/api/templates` | 200 | List templates |
| POST | `/api/templates` | 201 | Create template |
| GET | `/api/templates/{id}` | 200 | Get template |
| PUT | `/api/templates/{id}` | 200 | Update template |
| DELETE | `/api/templates/{id}` | 204 / 409 | Delete if allowed |
| POST | `/api/templates/{id}/preview` | 200 | Render preview only |
| POST | `/api/emails/test` | 202 | Send test email |

Only `/actuator/health` is public. All other API endpoints require a valid JWT.

## 5. Error behaviour
- Invalid request/recipient or missing variables: 400 with field-level details.
- Unknown template or resource: 404.
- Deleting a template with sent emails: 409.
- Provider failures: record error, retry to configured limit, then final failure/DLQ.
- Return JSON errors from one global handler. Never expose stack traces, secrets or internal implementation details.

## 6. Non-functional requirements
- Configuration separated for development, staging and production.
- No secrets or private keys committed to Git.
- Responsive UI for phone and desktop; every screen has loading, error and empty states.
- One frontend API module; frontend uses the real backend.
- Seed 100,000+ `email_message` rows over 90 days with multiple templates, recipients and statuses.
- Index and optimise common history/dashboard queries; measure performance.
- Fresh-clone setup must work by following README instructions.

## 7. Acceptance criteria
- Trigger returns quickly with 202/QUEUED before delivery completes.
- Email appears in Mailpit with rendered subject/body and history eventually shows SENT.
- Missing variables return 400 naming them; unknown template returns 404.
- Test email from UI appears in history with final status.
- History filters return correct results on seeded data.
- Provider failure demonstrates bounded retries and final failure.
- DLQ receives exhausted messages and authenticated UI replay works with auditability.
- Mail Assistant supports the three required voice intents and explicit send confirmation.
- CI, coverage and mutation targets are evidenced by reports.
