-- Local/dev performance seed for Email Notification System
-- Inserts 100,000 synthetic NORMAL records for the confirmed admin owner.
-- No outbox_events are created, so this script does not enqueue email delivery.
-- Reruns replace only rows with this script's dedicated recipient prefix.

USE email_notification_db;

START TRANSACTION;

DELETE FROM email_messages
WHERE owner_email = 'smiruthisai22@gmail.com'
  AND recipient LIKE 'seed-email-load-20270101-%@example.test';

INSERT INTO email_messages (
    recipient, subject, template_id, owner_email, rendered_body,
    status, source_type, attempt_count, retry_count, last_error,
    failed_at, version, created_at, updated_at, sent_at
)
SELECT
    CONCAT('seed-email-load-20270101-', LPAD(n, 6, '0'), '@example.test'),
    ELT(MOD(n, 4) + 1,
        'Your order confirmation',
        'Welcome to Growfin',
        'Your weekly account summary',
        'Notification: action required'),
    IF(MOD(n, 2) = 0, 1, 2),
    'smiruthisai22@gmail.com',
    CONCAT('<p>Performance test email record ', n, '</p>'),
    CASE
        WHEN MOD(n, 10) IN (0, 1) THEN 'QUEUED'
        WHEN MOD(n, 10) IN (2, 3) THEN 'FAILED'
        ELSE 'SENT'
    END,
    'NORMAL',
    IF(MOD(n, 10) IN (2, 3), 2, 1),
    IF(MOD(n, 10) IN (2, 3), 1, 0),
    IF(MOD(n, 10) IN (2, 3), 'Seeded performance-test failure', NULL),
    IF(MOD(n, 10) IN (2, 3),
       DATE_SUB(NOW(), INTERVAL MOD(n, 90) DAY), NULL),
    0,
    DATE_SUB(NOW(), INTERVAL (MOD(n, 90) * 86400 + MOD(n * 37, 86400)) SECOND),
    DATE_SUB(NOW(), INTERVAL (MOD(n, 90) * 86400 + MOD(n * 37, 86400)) SECOND),
    IF(MOD(n, 10) NOT IN (0, 1, 2, 3),
       DATE_SUB(NOW(), INTERVAL (MOD(n, 90) * 86400 + MOD(n * 37, 86400)) SECOND),
       NULL)
FROM (
    SELECT a.d + b.d*10 + c.d*100 + d.d*1000 + e.d*10000 AS n
    FROM
      (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
    CROSS JOIN
      (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b
    CROSS JOIN
      (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) c
    CROSS JOIN
      (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) d
    CROSS JOIN
      (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) e
) nums;

COMMIT;

SELECT COUNT(*) AS seeded_email_count
FROM email_messages
WHERE owner_email = 'smiruthisai22@gmail.com'
  AND recipient LIKE 'seed-email-load-20270101-%@example.test';

SELECT status, COUNT(*) AS total
FROM email_messages
WHERE owner_email = 'smiruthisai22@gmail.com'
  AND recipient LIKE 'seed-email-load-20270101-%@example.test'
GROUP BY status
ORDER BY status;

SELECT MIN(created_at) AS oldest_record, MAX(created_at) AS newest_record
FROM email_messages
WHERE owner_email = 'smiruthisai22@gmail.com'
  AND recipient LIKE 'seed-email-load-20270101-%@example.test';
