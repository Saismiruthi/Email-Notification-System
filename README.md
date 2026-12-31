# Email Notification System

A centralized asynchronous email notification service built using Spring Boot, Java 17, React, TypeScript, MySQL and RabbitMQ.

## Project Overview

The Email Notification System is designed to provide a central service for sending transactional emails such as order confirmations, OTP notifications and password resets.

Applications can submit email requests through REST APIs. The system is designed to process email delivery asynchronously using RabbitMQ and background workers.

## Planned Features

- Centralized email sending API
- Asynchronous email processing
- Transactional Outbox Pattern
- Reusable email templates
- Dynamic template variables and preview
- Email delivery history and status tracking
- Retry handling and Dead Letter Queue (DLQ)
- Mailpit integration
- JWT-based API security
- React dashboard
- AI-powered Mail Assistant

## Technology Stack

**Backend:** Java 17, Spring Boot, Spring Data JPA, Spring Security, Maven

**Frontend:** React, TypeScript

**Database and Messaging:** MySQL, RabbitMQ

**Email Testing:** Mailpit

**Testing and DevOps:** JUnit, Mockito, GitHub Actions, SonarQube, Docker Compose

## Project Structure

```text
Email-Notification-System/
├── backend/
├── frontend/
├── docs/
├── scripts/
├── .github/
├── AI_LOG.md
└── README.md
```

## Prerequisites

- Java 17
- Docker Desktop
- Node.js and npm
- Git

## Backend Testing

From the project root:

```powershell
cd backend
.\mvnw.cmd clean test
```

## Documentation

- [Requirements](docs/requirements.md)
- [System Design](docs/design.md)
- [Learning Map](docs/learning-map.md)
- [Deployment Plan](docs/deployment-plan.md)
- [AI Development Log](AI_LOG.md)

## Project Status

Currently under development as part of the Growfin Internship Capstone Project.

## Frontend Features

- Dashboard analytics and recent email activity
- Template listing, create/edit, deletion and backend previews
- Send Email workflow with explicit confirmation
- Email history filtering, pagination and detail drawer
- ADMIN-only DLQ inspection and replay
- Intent-based text/voice Mail Assistant using existing APIs

Frontend setup and commands are documented in `frontend/README.md`.

## Author

Developed as part of the Growfin Internship Capstone Project.