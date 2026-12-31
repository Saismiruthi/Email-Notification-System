# Deployment Plan — Initial Outline

> Planning draft. The target AWS services and deployment steps must be validated before deployment; no cloud resources are assumed to exist.

Frontend environment configuration uses `VITE_API_BASE_URL`; production CORS must explicitly allow only the deployed frontend origin. Development CORS is limited to `http://localhost:5173`. Static frontend assets can be deployed to S3/CloudFront while the Spring Boot API remains behind HTTPS.

## 1. Proposed AWS mapping
- **Frontend:** Amazon S3 + CloudFront for a static React build.
- **Backend:** Amazon ECS on Fargate for Spring Boot containers.
- **Database:** Amazon RDS for MySQL.
- **Message broker:** Amazon MQ for RabbitMQ, subject to broker/version and networking compatibility checks.
- **Secrets:** AWS Secrets Manager or Systems Manager Parameter Store.
- **Container images:** Amazon ECR.
- **Logs/metrics:** Amazon CloudWatch.
- **DNS/TLS:** Route 53 and AWS Certificate Manager, if a custom domain is used.

## 2. Deployment sequence
1. Create isolated development/staging/production configuration.
2. Provision networking, security groups and secrets.
3. Provision RDS MySQL and Amazon MQ for RabbitMQ.
4. Build and push backend container image to ECR.
5. Deploy backend and consumer services to ECS.
6. Apply database migrations in a controlled release step.
7. Publish React build to S3 and invalidate CloudFront cache.
8. Run health checks and smoke tests.
9. Verify template creation, trigger API, RabbitMQ processing and MailProvider delivery.
10. Promote to production after approval.

## 3. CI/CD
GitHub Actions is the mentor-approved replacement for the Jenkins deliverable. Planned workflows:
- Pull request: build backend/frontend, run tests, coverage checks and SonarQube Quality Gate.
- Main branch: repeat validation and build versioned artifacts/images.
- Deployment: deploy approved artifacts using GitHub environments and secrets.

## 4. Rollback
- Keep the previous known-good container image and frontend artifact.
- Roll back ECS services to the previous task definition/image.
- Restore the previous frontend artifact and invalidate CDN cache.
- Use backward-compatible database migrations; avoid destructive schema changes during the same release.
- Do not blindly roll back database data. Define backup/restore and migration recovery procedures.
- Check RabbitMQ backlog and in-flight messages after rollback; ensure consumers are compatible with queued message versions.

## 5. Items to finalise
- AWS region and account/environment ownership.
- Cost and free-tier constraints.
- VPC/subnet and security-group design.
- Production email provider (Mailpit is for local development/testing).
- Domain, TLS and monitoring requirements.
- Backup retention, RPO/RTO and operational ownership.
