# AI_LOG.md

## AI-Assisted Development Log

**Project:** Growfin Email Notification System  
**Development period:** December 2026

AI tools were used during development to assist with code generation, debugging, dependency configuration and implementation planning. All generated code was reviewed, integrated and tested as part of the development process.

### 1. Outbox Publisher – Jackson Dependency Compatibility

- **Task:** Implemented the Outbox Publisher to retrieve pending events from MySQL and publish them to RabbitMQ.
- **AI assistance:** Used AI to generate the initial publisher implementation.
- **Issue encountered:** The initial Jackson import was incompatible with the Jackson version used by Spring Boot 4.
- **Correction:** Updated the import to `tools.jackson.databind.ObjectMapper` and corrected the class declaration and logger configuration.
- **Verification:** Ran Maven clean test successfully.

### 2. RabbitMQ Publisher Confirmation API

- **Task:** Added publisher confirmations to ensure that outbox events are marked as published only after RabbitMQ acknowledges them.
- **AI assistance:** Used AI to implement confirmation handling with `CorrelationData`.
- **Issue encountered:** The generated code used `confirm.isAck()`, which is deprecated in Spring AMQP 4.
- **Correction:** Replaced `isAck()` with the supported `ack()` method.
- **Verification:** Maven clean test completed successfully.

### 3. JavaMailSender Bean Configuration

- **Task:** Integrated Mailpit SMTP through the MailProvider interface.
- **AI assistance:** Used AI to create the MailpitProvider implementation.
- **Issue encountered:** The application context failed to load because Spring could not find a `JavaMailSender` bean.
- **Correction:** Investigated the Surefire test report, identified the missing bean and created an explicit `MailConfig` class that provides a JavaMailSender bean.
- **Verification:** Re-ran Maven clean test. The application context loaded successfully.

### 4. Template Management and Validation

- **Task:** Implemented template creation, retrieval, updating, deletion and preview functionality.
- **AI assistance:** Used AI to generate DTOs, service methods, REST controller endpoints and global exception handling.
- **Review performed:** Checked request validation, response DTO usage, missing-template handling, duplicate template names and deletion restrictions for templates with sent emails.
- **Verification:** Maven clean test completed successfully after implementation.

### 5. Email Submission and Transactional Outbox

- **Task:** Implemented asynchronous email submission using the email service and transactional outbox.
- **AI assistance:** Used AI to generate the initial service implementation and DTOs.
- **Review performed:** Verified that the email record and corresponding outbox event are saved within the same database transaction.
- **Verification:** Maven clean test completed successfully.

### 6. Phase 1 – Contract and Security Foundation

- **Task:** Implemented the approved Phase 1 contract and security foundation.
- **AI assistance:** Assisted with JWT role mapping, endpoint authorization, template-name submission with legacy template-ID compatibility, public registration/login and health access.
- **Implementation decisions:** Registration always assigned the default `USER` role. Template management was restricted to `ADMIN`, while `USER` could view permitted templates and send emails. `SUPPORT` was limited to permitted history and support operations.
- **Review finding:** The initial authorization work did not fully cover email ownership. Role checks alone could permit a `USER` to inspect or operate on another user's email record.
- **Correction:** Added owner-aware email history/detail queries and ownership checks for supported email operations, with authenticated principal information reused from the existing JWT security implementation.
- **Verification:** Focused security tests and the complete backend suite were run. Phase 1 was completed before Phase 2 began.

### 7. Phase 2 – State and Persistence Hardening

- **Task:** Added controlled email state transitions, cancellation, retry, optimistic locking, transition auditing and database migrations.
- **AI assistance:** Assisted with Flyway configuration, state-transition services, cancellation/retry endpoints, sent-record immutability and DLQ replay audit fields.
- **Implementation decisions:** Existing RabbitMQ, transactional outbox, retry worker and DLQ architecture were preserved. Sent email content and delivery timestamps were made non-updatable at the JPA mapping level. State changes were routed through dedicated operations.
- **Verification:** Focused Phase 2 tests and the complete backend test suite were run.

### 8. Manual Retry Limit Correction

- **Task:** Implemented manual retry of failed emails using the existing outbox.
- **AI mistake or missed requirement:** The first retry implementation incremented the database retry count but published a new `EmailEvent` with retry count `0`.
- **Why it was incorrect:** `EmailRetryService` used the event retry count to decide whether to retry or route a message to the DLQ. Resetting the event count could bypass the configured maximum and allow repeated manual retries to continue indefinitely.
- **How it was identified:** Review of `EmailStateTransitionService`, `EmailRetryService` and the `EmailEvent` payload showed that persisted and published retry counts were inconsistent.
- **Correction:** Manual retry now publishes the persisted retry count. Retry-limit tests reject manual retry when the configured maximum is reached, and the existing retry/DLQ routing behavior continues to use the event count.

### 9. Flyway Migration Compatibility Correction

- **Task:** Introduced Flyway migrations for Phase 2 schema changes.
- **AI mistake or incomplete work:** The initial migration used assumptions that did not match the existing MySQL schema and did not fully cover a non-empty database without Flyway history.
- **Why it was incorrect:** The existing `email_messages.status` column was an ENUM containing `FAILED`, `PROCESSING`, `QUEUED` and `SENT`, and the existing `users` table did not contain `enabled`. The migration also needed to handle both fresh databases and existing databases safely.
- **How it was identified:** Review of the entities, actual MySQL schema information and Flyway configuration identified the mismatches.
- **Correction:** Added a non-destructive baseline migration and a Phase 2 migration that conditionally adds missing columns, extends the status ENUM to include `CANCELLED`, creates missing audit tables and preserves existing records. Flyway baseline version `0` was configured for an existing database with no history.
- **Verification:** Testcontainers migration tests reproduced the existing schema, including the status ENUM. Fresh and existing database paths were tested, and existing data was checked after migration.

### 10. Complete Frontend Operations

- **Task:** Completed Template Management, Send Email, Email History, DLQ management and an intent-based text/voice Mail Assistant.
- **AI assistance:** Added typed Axios modules, TanStack Query workflows, Mantine UI pages and browser Speech API integration.
- **Safety decisions:** Email send actions require explicit confirmation. The assistant does not claim external LLM integration and uses existing backend APIs only. Final delivery status remains authoritative from backend history/detail endpoints.
- **Verification:** Frontend lint, production build and 25 Vitest tests passed. Backend clean test completed with 115 tests passing.

### 10. DLQ Replay Locking and Audit Correction

- **Task:** Improved DLQ replay to include concurrency protection and audit metadata.
- **AI mistake or incomplete work:** The initial replay implementation locked the DLQ record but loaded the associated email with a normal query and did not fully persist replay failures or request-time information.
- **Why it was incorrect:** Replay could race with email processing, and failed replay attempts did not consistently record the requested time, outcome or failure reason.
- **How it was identified:** Review of `DeadLetterService`, `EmailMessageRepository` and replay tests identified the missing email lock and incomplete audit behavior.
- **Correction:** Replay now locks both the DLQ record and associated email, validates that the email is `FAILED`, records replay request time at the beginning of the operation and records success or failure audit information. The replay outbox event ID refers to the actual created outbox event.

### 11. Provider Success and Persistence Failure Handling

- **Task:** Separate provider delivery from persisted status updates.
- **AI mistake or incomplete work:** The initial processing flow treated all exceptions after calling `MailProvider.send` as provider failures.
- **Why it was incorrect:** A database or persistence failure after a successful provider send could trigger automatic retry and potentially duplicate a message that had already been delivered.
- **How it was identified:** Review of the provider call and subsequent mark-SENT operation showed that provider success and persistence success were not distinguishable.
- **Correction:** Provider sending and mark-SENT persistence are now separate operations. Post-send persistence failure produces a dedicated recovery exception and no automatic retry. The recovery strategy is documented separately and does not claim exactly-once SMTP delivery.

## Development and Verification Notes

- AI-generated code was reviewed and modified before integration.
- Build failures were investigated using Maven test reports and application error messages.
- Maven Wrapper was used to build and test the backend.
- Phase 2 focused tests were run for state transitions, retry limits, ownership, DLQ replay, processing failures and migration compatibility.
- Final complete Maven test result for the reviewed Phase 2 implementation: **81 tests, 0 failures, 0 errors, 0 skipped**.
- Flyway migration tests used **Testcontainers MySQL 8.0.36** for fresh and existing database scenarios.
- Validation against the actual **MySQL 26.10.0** server remains pending on a backup or staging database. The actual database was not connected to or modified.
- No deployment or push was performed.
- Phase 3 frontend and Mail Assistant work was not completed or claimed as complete.

## Conclusion

AI assistance helped accelerate implementation and debugging. However, generated suggestions were not accepted blindly. Errors were investigated, corrections were applied, and the resulting code was verified through the project's build and test process.