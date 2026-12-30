CREATE TABLE IF NOT EXISTS dlq_replay_audits (
    id BIGINT NOT NULL AUTO_INCREMENT,
    dead_letter_id BIGINT NOT NULL,
    email_id BIGINT NOT NULL,
    requested_by VARCHAR(150) NULL,
    requested_at DATETIME NOT NULL,
    outcome VARCHAR(30) NOT NULL,
    failure_reason TEXT NULL,
    outbox_event_id BIGINT NULL,
    PRIMARY KEY (id),
    INDEX idx_dlq_replay_audit_dead_letter (dead_letter_id),
    INDEX idx_dlq_replay_audit_email (email_id)
) ENGINE=InnoDB;
