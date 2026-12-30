SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'users'
       AND column_name = 'enabled') = 0,
    'ALTER TABLE users ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS email_transition_audits (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email_id BIGINT NOT NULL,
    previous_status VARCHAR(30) NOT NULL,
    new_status VARCHAR(30) NOT NULL,
    operation_type VARCHAR(50) NOT NULL,
    actor_user_id BIGINT NULL,
    actor_email VARCHAR(150) NULL,
    reason TEXT NULL,
    occurred_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_transition_email_id (email_id),
    INDEX idx_transition_occurred_at (occurred_at)
) ENGINE=InnoDB;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'status'
       AND column_type LIKE '%CANCELLED%') = 0,
    "ALTER TABLE email_messages MODIFY COLUMN status ENUM('FAILED','PROCESSING','QUEUED','SENT','CANCELLED') NOT NULL",
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'owner_email') = 0,
    'ALTER TABLE email_messages ADD COLUMN owner_email VARCHAR(150) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'cancelled_at') = 0,
    'ALTER TABLE email_messages ADD COLUMN cancelled_at DATETIME NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'cancelled_by') = 0,
    'ALTER TABLE email_messages ADD COLUMN cancelled_by VARCHAR(150) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'failed_at') = 0,
    'ALTER TABLE email_messages ADD COLUMN failed_at DATETIME NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'version') = 0,
    'ALTER TABLE email_messages ADD COLUMN version BIGINT NOT NULL DEFAULT 0',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'dead_letter_messages'
       AND column_name = 'replay_requested_by') = 0,
    'ALTER TABLE dead_letter_messages ADD COLUMN replay_requested_by VARCHAR(150) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'dead_letter_messages'
       AND column_name = 'replay_requested_at') = 0,
    'ALTER TABLE dead_letter_messages ADD COLUMN replay_requested_at DATETIME NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'dead_letter_messages'
       AND column_name = 'replay_outcome') = 0,
    'ALTER TABLE dead_letter_messages ADD COLUMN replay_outcome VARCHAR(30) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'dead_letter_messages'
       AND column_name = 'replay_outbox_event_id') = 0,
    'ALTER TABLE dead_letter_messages ADD COLUMN replay_outbox_event_id BIGINT NULL',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND index_name = 'idx_email_messages_status_created') = 0,
    'CREATE INDEX idx_email_messages_status_created ON email_messages (status, created_at)',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND index_name = 'idx_email_messages_owner_created') = 0,
    'CREATE INDEX idx_email_messages_owner_created ON email_messages (owner_email, created_at)',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'dead_letter_messages'
       AND index_name = 'idx_dead_letters_replay_outbox') = 0,
    'CREATE INDEX idx_dead_letters_replay_outbox ON dead_letter_messages (replay_outbox_event_id)',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
