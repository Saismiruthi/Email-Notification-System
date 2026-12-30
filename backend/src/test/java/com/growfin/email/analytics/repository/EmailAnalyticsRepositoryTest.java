
package com.growfin.email.analytics.repository;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailSourceType;
import com.growfin.email.enums.EmailStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class EmailAnalyticsRepositoryTest {

    @Autowired
    private EmailAnalyticsRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldCountOnlyNormalEmailsByStatusWithinDateRange() {

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 1, 0, 0);

        LocalDateTime end =
                LocalDateTime.of(2026, 12, 4, 0, 0);

        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 1, 10, 0)
        );

        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 2, 11, 0)
        );

        saveEmail(
                EmailStatus.FAILED,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 2, 12, 0)
        );

        // TEST email should not be included.
        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.TEST,
                LocalDateTime.of(2026, 12, 2, 13, 0)
        );

        // Outside the requested date range.
        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 4, 0, 0)
        );

        entityManager.flush();
        entityManager.clear();

        List<Object[]> results =
                repository.countEmailsByStatus(
                        EmailSourceType.NORMAL,
                        start,
                        end
                );

        Map<EmailStatus, Long> counts = results.stream()
                .collect(Collectors.toMap(
                        row -> (EmailStatus) row[0],
                        row -> ((Number) row[1]).longValue()
                ));

        assertEquals(2L, counts.get(EmailStatus.SENT));
        assertEquals(1L, counts.get(EmailStatus.FAILED));
        assertEquals(2, results.size());
    }

    @Test
    void shouldGroupNormalEmailsByDateAndStatus() {

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 1, 0, 0);

        LocalDateTime end =
                LocalDateTime.of(2026, 12, 4, 0, 0);

        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 1, 10, 0)
        );

        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 1, 11, 0)
        );

        saveEmail(
                EmailStatus.FAILED,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 1, 12, 0)
        );

        saveEmail(
                EmailStatus.QUEUED,
                EmailSourceType.NORMAL,
                LocalDateTime.of(2026, 12, 3, 9, 0)
        );

        // TEST email should be excluded.
        saveEmail(
                EmailStatus.SENT,
                EmailSourceType.TEST,
                LocalDateTime.of(2026, 12, 1, 13, 0)
        );

        entityManager.flush();
        entityManager.clear();

        List<Object[]> results =
                repository.findDailyEmailActivity(
                        EmailSourceType.NORMAL.name(),
                        start,
                        end
                );
        assertEquals(3, results.size());

        assertGroupExists(
                results,
                LocalDate.of(2026, 12, 1),
                EmailStatus.SENT,
                2L
        );

        assertGroupExists(
                results,
                LocalDate.of(2026, 12, 1),
                EmailStatus.FAILED,
                1L
        );

        assertGroupExists(
                results,
                LocalDate.of(2026, 12, 3),
                EmailStatus.QUEUED,
                1L
        );
    }


    private void saveEmail(
            EmailStatus status,
            EmailSourceType sourceType,
            LocalDateTime createdAt
    ) {
        EmailMessage email = new EmailMessage();

        email.setRecipient("test@example.com");
        email.setSubject("Analytics test");
        email.setRenderedBody("Test body");
        email.setStatus(status);
        email.setSourceType(sourceType);

        // Persist first. @PrePersist will initially set the timestamps.
        entityManager.persist(email);
        entityManager.flush();

        // Restore the timestamp required by this test.
        entityManager.createNativeQuery("""
            UPDATE email_messages
            SET created_at = :createdAt,
                updated_at = :createdAt
            WHERE id = :id
            """)
                .setParameter("createdAt", createdAt)
                .setParameter("id", email.getId())
                .executeUpdate();
    }



    private void assertGroupExists(
            List<Object[]> results,
            LocalDate expectedDate,
            EmailStatus expectedStatus,
            long expectedCount
    ) {

        boolean found = results.stream().anyMatch(row -> {

            LocalDate actualDate = convertDate(row[0]);

            EmailStatus actualStatus =
                    row[1] instanceof EmailStatus status
                            ? status
                            : EmailStatus.valueOf(row[1].toString());

            long actualCount = ((Number) row[2]).longValue();

            return actualDate.equals(expectedDate)
                    && actualStatus == expectedStatus
                    && actualCount == expectedCount;
        });

        assertTrue(
                found,
                "Expected group not found: "
                        + expectedDate + " / " + expectedStatus
        );
    }


    private LocalDate convertDate(Object value) {

        if (value instanceof LocalDate date) {
            return date;
        }

        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }

        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }

        throw new IllegalStateException(
                "Unexpected date type: " + value
        );
    }
}
