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

## Development and Verification Notes

- AI-generated code was reviewed and modified before integration.
- Build failures were investigated using Maven test reports and application error messages.
- Maven Wrapper was used to build and test the backend.
- Successful builds confirmed compilation and application-context loading; additional unit, integration and end-to-end tests are still required to validate complete application behaviour.

## Conclusion

AI assistance helped accelerate implementation and debugging. However, generated suggestions were not accepted blindly. Errors were investigated, corrections were applied, and the resulting code was verified through the project's build and test process.