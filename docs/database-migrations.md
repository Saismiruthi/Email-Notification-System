# Database migrations

Flyway is enabled for non-test application profiles and validates the schema at startup.
Hibernate schema generation is disabled for production configuration with
`spring.jpa.hibernate.ddl-auto=validate`.

## Apply

Run the backend through its normal Maven/Spring Boot startup process. Flyway
executes versioned scripts from `src/main/resources/db/migration` before the
application uses JPA.

## Baseline and Phase 2 migrations

- `V1__baseline_existing_schema.sql` creates missing core tables using
  `CREATE TABLE IF NOT EXISTS`. It is intentionally non-destructive for existing
  databases.
- `V2__phase2_email_state_persistence.sql` conditionally adds Phase 2 columns
  and indexes by checking MySQL metadata. It does not use
  `ADD COLUMN IF NOT EXISTS` or unconditional `CREATE INDEX`.
- `V2` adds `users.enabled` with `DEFAULT TRUE`, extends the existing
  `email_messages.status` ENUM to include `CANCELLED`, adds missing Phase 2
  columns, creates `email_transition_audits`, and preserves existing enum values
  and rows.

Existing email records receive the optimistic-lock default value through the
migration. No existing tables or columns are dropped.

The migrations were exercised on MySQL 8.0.36 using Testcontainers. The
reported MySQL 26.10.0 server was not connected to or modified. Confirm the
exact real-server behavior on a backup or staging copy before applying
migrations.

## Rollback considerations

Flyway Community Edition does not execute automatic rollback scripts. Rollback
must be performed from a database backup or a separately reviewed,
forward-compatible corrective migration.

Do not manually revert Phase 2 columns while application code expects them.
If rollback is required:

1. Stop application instances.
2. Restore the pre-migration database backup or run an approved corrective
   migration.
3. Deploy application code compatible with that schema.
4. Verify email transition audit and DLQ replay records before reopening traffic.
