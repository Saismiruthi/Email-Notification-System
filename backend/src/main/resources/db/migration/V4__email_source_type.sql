SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'email_messages'
       AND column_name = 'source_type') = 0,
    "ALTER TABLE email_messages ADD COLUMN source_type ENUM('NORMAL','TEST') NOT NULL DEFAULT 'NORMAL'",
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE email_messages
SET source_type = 'NORMAL'
WHERE source_type IS NULL;
