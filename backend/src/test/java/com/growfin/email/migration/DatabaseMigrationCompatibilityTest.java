package com.growfin.email.migration;

import com.growfin.email.EmailNotificationApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class DatabaseMigrationCompatibilityTest {

    @Container
    private static final MySQLContainer<?> MYSQL =
            new MySQLContainer<>("mysql:8.0.36")
                    .withDatabaseName("email_notification_db")
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void shouldMigrateExistingDatabaseAndPreserveData() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(),
                MYSQL.getUsername(),
                MYSQL.getPassword()
        ); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE users (
                        id BIGINT NOT NULL AUTO_INCREMENT,
                        email VARCHAR(150) NOT NULL,
                        password VARCHAR(255) NOT NULL,
                        role VARCHAR(50) NOT NULL,
                        created_at DATETIME NOT NULL,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_users_email (email)
                    ) ENGINE=InnoDB
                    """);
            statement.execute("""
                    CREATE TABLE email_templates (
                        id BIGINT NOT NULL AUTO_INCREMENT,
                        name VARCHAR(100) NOT NULL,
                        subject VARCHAR(255) NOT NULL,
                        html_body TEXT NOT NULL,
                        created_at DATETIME NOT NULL,
                        updated_at DATETIME NOT NULL,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_email_templates_name (name)
                    ) ENGINE=InnoDB
                    """);
            statement.execute("""
                    CREATE TABLE email_messages (
                        id BIGINT NOT NULL AUTO_INCREMENT,
                        recipient VARCHAR(255) NOT NULL,
                        subject VARCHAR(255) NOT NULL,
                        template_id BIGINT NULL,
                        rendered_body LONGTEXT NULL,
                        status ENUM('FAILED','PROCESSING','QUEUED','SENT') NOT NULL,
                        attempt_count INT NOT NULL DEFAULT 0,
                        retry_count INT NOT NULL DEFAULT 0,
                        last_error TEXT NULL,
                        created_at DATETIME NOT NULL,
                        updated_at DATETIME NOT NULL,
                        sent_at DATETIME NULL,
                        PRIMARY KEY (id)
                    ) ENGINE=InnoDB
                    """);
            statement.execute("""
                    CREATE TABLE outbox_events (
                        id BIGINT NOT NULL AUTO_INCREMENT,
                        event_type VARCHAR(100) NOT NULL,
                        payload TEXT NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        created_at DATETIME NOT NULL,
                        published_at DATETIME NULL,
                        publish_attempts INT NOT NULL DEFAULT 0,
                        PRIMARY KEY (id)
                    ) ENGINE=InnoDB
                    """);
            statement.execute("""
                    CREATE TABLE dead_letter_messages (
                        id BIGINT NOT NULL AUTO_INCREMENT,
                        email_message_id BIGINT NOT NULL,
                        event_type VARCHAR(100) NOT NULL,
                        status VARCHAR(30) NOT NULL,
                        failure_reason TEXT NULL,
                        replay_count INT NOT NULL DEFAULT 0,
                        created_at DATETIME NOT NULL,
                        last_replayed_at DATETIME NULL,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_dead_letter_email_message_id (email_message_id)
                    ) ENGINE=InnoDB
                    """);
            statement.execute("""
                    INSERT INTO email_messages (
                        recipient, subject, template_id, rendered_body,
                        status, attempt_count, retry_count, created_at, updated_at
                    ) VALUES (
                        'existing@example.com', 'Existing', NULL, '<p>Existing</p>',
                        'SENT', 1, 0, NOW(), NOW()
                    )
                    """);
            statement.execute("""
                    INSERT INTO users (
                        email, password, role, created_at
                    ) VALUES (
                        'existing@example.com', 'hash', 'USER', NOW()
                    )
                    """);
            statement.execute("""
                    INSERT INTO email_templates (
                        name, subject, html_body, created_at, updated_at
                    ) VALUES (
                        'existing-template', 'Existing', '<p>Existing</p>', NOW(), NOW()
                    )
                    """);
            statement.execute("""
                    INSERT INTO outbox_events (
                        event_type, payload, status, created_at, publish_attempts
                    ) VALUES (
                        'EMAIL_SEND', '{}', 'PENDING', NOW(), 0
                    )
                    """);
            statement.execute("""
                    INSERT INTO dead_letter_messages (
                        email_message_id, event_type, status, failure_reason,
                        replay_count, created_at
                    ) VALUES (
                        77, 'EMAIL_SEND', 'PENDING', 'existing failure', 0, NOW()
                    )
                    """);
        }

        migrate(
                MYSQL.getJdbcUrl(),
                MYSQL.getUsername(),
                MYSQL.getPassword()
        );

        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(),
                MYSQL.getUsername(),
                MYSQL.getPassword()
        )) {
            assertTrue(columnExists(connection, "email_messages", "owner_email"));
            assertTrue(columnExists(connection, "email_messages", "version"));
            assertTrue(columnExists(connection, "email_messages", "source_type"));
            assertTrue(columnExists(connection, "users", "enabled"));
            assertTrue(columnExists(
                    connection,
                    "dead_letter_messages",
                    "replay_requested_by"
            ));
            assertTrue(tableExists(connection, "email_transition_audits"));
            assertTrue(tableExists(connection, "dlq_replay_audits"));
            assertTrue(tableExists(connection, "email_templates"));
            assertTrue(tableExists(connection, "outbox_events"));

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT source_type FROM email_messages " +
                                 "WHERE recipient = 'existing@example.com'"
                 )) {
                assertTrue(resultSet.next());
                assertTrue("NORMAL".equals(resultSet.getString("source_type")));
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT COLUMN_TYPE FROM information_schema.COLUMNS " +
                                 "WHERE TABLE_SCHEMA = DATABASE() " +
                                 "AND TABLE_NAME = 'email_messages' " +
                                 "AND COLUMN_NAME = 'status'"
                 )) {
                assertTrue(resultSet.next());
                String columnType = resultSet.getString("COLUMN_TYPE");
                assertTrue(columnType.contains("FAILED"));
                assertTrue(columnType.contains("PROCESSING"));
                assertTrue(columnType.contains("QUEUED"));
                assertTrue(columnType.contains("SENT"));
                assertTrue(columnType.contains("CANCELLED"));
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT recipient, subject, rendered_body " +
                                 "FROM email_messages " +
                                 "WHERE recipient = 'existing@example.com'"
                 )) {
                assertTrue(resultSet.next());
                assertTrue("Existing".equals(resultSet.getString("subject")));
                assertTrue(
                        "<p>Existing</p>".equals(
                                resultSet.getString("rendered_body")
                        )
                );
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT email, role FROM users " +
                                 "WHERE email = 'existing@example.com'"
                 )) {
                assertTrue(resultSet.next());
                assertTrue("USER".equals(resultSet.getString("role")));
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT name FROM email_templates " +
                                 "WHERE name = 'existing-template'"
                 )) {
                assertTrue(resultSet.next());
                assertTrue("existing-template".equals(resultSet.getString("name")));
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT event_type FROM outbox_events " +
                                 "WHERE event_type = 'EMAIL_SEND'"
                 )) {
                assertTrue(resultSet.next());
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT failure_reason FROM dead_letter_messages " +
                                 "WHERE email_message_id = 77"
                 )) {
                assertTrue(resultSet.next());
                assertTrue(
                        "existing failure".equals(
                                resultSet.getString("failure_reason")
                        )
                );
            }
        }
    }

    @Test
    void shouldMigrateFreshDatabase() throws Exception {
        String freshDatabase = "email_notification_fresh";
        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl().replace(
                        "/email_notification_db",
                        "/"
                ),
                "root",
                MYSQL.getPassword()
        ); Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + freshDatabase);
            statement.execute(
                    "GRANT ALL PRIVILEGES ON " + freshDatabase
                            + ".* TO 'test'@'%'"
            );
        }

        String freshJdbcUrl = MYSQL.getJdbcUrl()
                .replace("/email_notification_db", "/" + freshDatabase);
        migrate(freshJdbcUrl, MYSQL.getUsername(), MYSQL.getPassword());

        try (Connection connection = DriverManager.getConnection(
                freshJdbcUrl,
                MYSQL.getUsername(),
                MYSQL.getPassword()
        )) {
            assertTrue(tableExists(connection, "email_messages"));
            assertTrue(tableExists(connection, "dead_letter_messages"));
            assertTrue(tableExists(connection, "email_transition_audits"));
            assertTrue(tableExists(connection, "dlq_replay_audits"));
            assertTrue(columnExists(connection, "email_messages", "owner_email"));
            assertTrue(columnExists(connection, "email_messages", "version"));
            assertTrue(columnExists(connection, "email_messages", "source_type"));
        }
    }

    @Test
    void shouldStartApplicationWithValidatedHibernateSchema() {
        String database = "email_notification_validate";
        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl().replace("/email_notification_db", "/"),
                "root",
                MYSQL.getPassword()
        ); Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + database);
            statement.execute(
                    "GRANT ALL PRIVILEGES ON " + database + ".* TO 'test'@'%'"
            );
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to create validation database",
                    exception
            );
        }

        String jdbcUrl = MYSQL.getJdbcUrl()
                .replace("/email_notification_db", "/" + database);
        migrate(
                jdbcUrl,
                MYSQL.getUsername(),
                MYSQL.getPassword()
        );

        SpringApplication application =
                new SpringApplication(EmailNotificationApplication.class);
        application.setDefaultProperties(Map.of(
                "spring.datasource.url", jdbcUrl,
                "spring.datasource.username", MYSQL.getUsername(),
                "spring.datasource.password", MYSQL.getPassword(),
                "spring.flyway.enabled", "false",
                "spring.jpa.hibernate.ddl-auto", "validate",
                "spring.rabbitmq.listener.simple.auto-startup", "false"
        ));

        try (ConfigurableApplicationContext context =
                     application.run(
                             "--spring.datasource.url=" + jdbcUrl,
                             "--spring.datasource.username="
                                     + MYSQL.getUsername(),
                             "--spring.datasource.password="
                                     + MYSQL.getPassword(),
                             "--spring.datasource.driver-class-name="
                                     + "com.mysql.cj.jdbc.Driver",
                             "--spring.flyway.enabled=false",
                             "--spring.jpa.hibernate.ddl-auto=validate",
                             "--spring.rabbitmq.listener.simple.auto-startup=false"
                     )) {
            assertTrue(context.isActive());
        }
    }

    private void migrate(String jdbcUrl, String username, String password) {
        Flyway.configure()
                .dataSource(jdbcUrl, username, password)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load()
                .migrate();
    }

    private boolean tableExists(Connection connection, String table)
            throws Exception {
        try (ResultSet resultSet = connection.getMetaData()
                .getTables(null, connection.getCatalog(), table, null)) {
            return resultSet.next();
        }
    }

    private boolean columnExists(
            Connection connection,
            String table,
            String column
    ) throws Exception {
        try (ResultSet resultSet = connection.getMetaData()
                .getColumns(null, connection.getCatalog(), table, column)) {
            return resultSet.next();
        }
    }
}
