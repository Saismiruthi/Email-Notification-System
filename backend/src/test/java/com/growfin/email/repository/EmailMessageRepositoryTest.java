package com.growfin.email.repository;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailSourceType;
import com.growfin.email.enums.EmailStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class EmailMessageRepositoryTest {

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Test
    void shouldCountOnlyNormalEmailsForStatusAndTimeRanges() {
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusMinutes(1);

        EmailMessage normal = email(
                EmailStatus.SENT,
                EmailSourceType.NORMAL
        );
        normal.setSentAt(LocalDateTime.now());
        emailMessageRepository.save(normal);

        EmailMessage test = email(
                EmailStatus.SENT,
                EmailSourceType.TEST
        );
        test.setSentAt(LocalDateTime.now());
        emailMessageRepository.save(test);

        assertEquals(
                1,
                emailMessageRepository.countByStatusAndSentAtBetween(
                        EmailStatus.SENT,
                        start,
                        end
                )
        );
    }

    private EmailMessage email(
            EmailStatus status,
            EmailSourceType sourceType
    ) {
        EmailMessage email = new EmailMessage();
        email.setRecipient("repository-test@example.com");
        email.setSubject("Repository test");
        email.setRenderedBody("<p>Repository test</p>");
        email.setStatus(status);
        email.setSourceType(sourceType);
        email.setAttemptCount(1);
        email.setRetryCount(0);
        return email;
    }
}
