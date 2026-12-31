# Email Notification System — Design Document (Phase 1 Draft)

> Status: planning baseline. Update this document when implementation decisions or measured behaviour change.

## 1. Goals
Provide a secure, asynchronous, searchable transactional email service. The trigger request must not wait for SMTP delivery. The system must tolerate provider outages, worker restarts and duplicate message delivery.

## 2. Architecture

```text
React UI (Dashboard, Templates, Test Send, History, Mail Assistant)
                 |
             REST + JWT
                 |
       Spring Boot API / Services
          |              |
          v              v
        MySQL       Outbox Publisher
          ^              |
          |              v
   Email Consumer <--- RabbitMQ
          |
     MailProvider
          |
        Mailpit
```

### Components
- **React:** four required screens plus Mail Assistant.
- **Spring Boot API:** authentication, validation, controllers, DTOs and application services.
- **MySQL:** templates, email messages and transactional outbox records.
- **Outbox publisher:** publishes committed outbox events to RabbitMQ and marks them published.
- **RabbitMQ:** durable email-job queue and dead-letter routing.
- **Email consumer:** processes jobs, renders templates, invokes provider and updates message status.
- **MailProvider:** interface with Mailpit and mock implementations; optional real provider can be added behind the same interface.

## 3. Key architectural decisions

### 3.1 RabbitMQ
Use RabbitMQ rather than an in-memory or database-polled queue. It separates producers from consumers and supports durable queues, persistent messages, acknowledgements, redelivery and dead-letter routing. These guarantees depend on correct broker configuration and do not provide exactly-once email delivery.

Initial naming proposal:
- Exchange: `email.exchange`
- Main queue: `email.queue`
- Routing key: `email.send`
- Dead-letter exchange: `email.dlx`
- Dead-letter queue: `email.dlq`

Final topology and retry routing will be verified in implementation.

### 3.2 Transactional Outbox
The API must not commit an email row and then risk losing the job if publishing to RabbitMQ fails. Save the email message and an outbox event in the same MySQL transaction. A publisher later sends pending outbox events to RabbitMQ. Publishing is retried and made idempotent. The API returns 202 after the database transaction commits; delivery remains asynchronous.

### 3.3 Delivery and retries
The consumer processes a message and acknowledges it only after the outcome is safely recorded. Provider failures use a bounded retry policy with delay/backoff. Once retries are exhausted, route the message to the DLQ and expose it for inspection. Redelivery and replay can cause duplicate attempts; use stable job/message identifiers and idempotent state transitions. SMTP cannot generally guarantee exactly-once delivery.

### 3.4 DLQ UI replay
Provide protected endpoints/UI to list and inspect dead-lettered jobs and request replay. Replay must:
- require an authenticated, authorised operator;
- record who replayed it and when;
- preserve original failure information;
- avoid multiple simultaneous replays of the same item;
- republish a controlled job and track its new processing outcome.
Exact role model is a design decision to finalise; JWT authentication itself is mandatory. Do not assume Admin/Viewer roles are part of the selected stretch.

### 3.5 Provider Strategy
Define `MailProvider` with a send operation. Implement Mailpit for local SMTP and a mock provider for tests. Select provider through configuration. Keep provider-specific details out of the consumer.

### 3.6 DTO boundaries
Controllers accept request DTOs and return response DTOs. JPA entities are never exposed directly from API endpoints.

## 4. Data model — initial proposal

### `email_template`
- `id` primary key
- `name` unique
- `subject`
- `body_html`
- `created_at`, `updated_at`

### `email_message`
- `id` primary key
- `template_id` foreign key
- `recipient`
- `variables` JSON
- `rendered_subject`
- `rendered_body` (proposed extension for detail/history reproducibility)
- `status` (`QUEUED`, `SENT`, `FAILED`; internal processing state may be represented separately)
- `attempts`
- `last_error`
- `created_at`, `sent_at`

### `outbox_event` (proposed)
- `id` primary key
- `aggregate_id` / `email_message_id`
- `event_type`
- `payload`
- `created_at`
- `published_at`
- `publish_attempts`
- `last_error`

### DLQ/replay audit (proposed)
Store a stable job identifier, original message reference, failure reason, dead-letter time, replay count and replay audit fields. Final schema depends on chosen RabbitMQ retry/DLX design.

### Index proposals
- `email_message(status, created_at)`
- `email_message(recipient, created_at)`
- `email_message(created_at)`
- foreign key/index on `template_id`
- outbox index for unpublished events
Validate with query plans and 100k+ seed data; revise based on measured queries.

## 5. API contracts
The required endpoint list and success/error statuses are maintained in `requirements.md`. Additional protected DLQ endpoints will be designed before implementation, for example:
- `GET /api/admin/dlq` — list dead-lettered jobs with pagination.
- `GET /api/admin/dlq/{id}` — inspect failure and replay metadata.
- `POST /api/admin/dlq/{id}/replay` — request replay.
These are proposed endpoints, not prescribed names from the brief.

## 6. Security
- JWT required for all endpoints except `/actuator/health`.
- Store secrets and signing keys outside source control.
- Validate request data and escape template variables inserted into HTML.
- Protect DLQ inspection/replay; define least-privilege authorisation before exposing replay.
- Never return stack traces or sensitive provider credentials.

## 7. Observability and failure handling
Record message ID, attempt count, timestamps, provider outcome and safe error details. Handle broker outage through outbox retries. Handle consumer crash through RabbitMQ redelivery and idempotent processing. Handle provider outage through bounded retries and DLQ. Provide health checks and useful logs without secrets.

## 8. Design patterns
- Template Method: fixed email-processing workflow with customisable steps, if it genuinely clarifies the implementation.
- Producer–Consumer: API/publisher produces jobs; consumer processes them.
- Strategy: `MailProvider` implementations.
- DTO: API input/output boundaries.
- Supporting patterns: Repository and Adapter where appropriate.

## 9. Open decisions to validate
- Retry count, backoff and retry topology (delayed retry queues vs application-scheduled republish).
- Exact DLQ schema and replay authorisation.
- JWT issuer/key strategy and local user provisioning.
- Production email provider and AWS deployment services.
- Performance targets for history/dashboard queries.

## 10. Frontend integration

The React frontend uses one Axios client for authentication, JWT attachment and centralized error handling. TanStack Query owns server-state caching and invalidation. Send Email requires explicit confirmation and remains separate from request acceptance: the backend response represents `QUEUED`, not final SMTP delivery. Email History owns server pagination and status/recipient/date filters. DLQ replay is ADMIN-only. The Mail Assistant is an intent-based text/voice interface over existing APIs; no external LLM is configured.
