
package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.messaging.MailProvider;
import com.growfin.email.repository.EmailMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailProcessingService {

    private final EmailMessageRepository emailMessageRepository;
    private final MailProvider mailProvider;

    public void processEmail(Long emailMessageId) {

        int claimed = emailMessageRepository
                .claimEmailForProcessing(emailMessageId);

        if (claimed == 0) {

            if (!emailMessageRepository.existsById(emailMessageId)) {
                throw new IllegalArgumentException(
                        "Email not found: " + emailMessageId
                );
            }

            log.info(
                    "Email {} was already claimed or is not queued. Skipping.",
                    emailMessageId
            );
            return;
        }

        EmailMessage email = emailMessageRepository
                .findById(emailMessageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Email not found: " + emailMessageId
                        )
                );

        try {
            mailProvider.send(
                    email.getRecipient(),
                    email.getSubject(),
                    email.getRenderedBody()
            );

            email.setStatus(EmailStatus.SENT);
            email.setSentAt(LocalDateTime.now());
            email.setLastError(null);

            emailMessageRepository.save(email);

            log.info("Email {} sent successfully.", emailMessageId);

        } catch (Exception exception) {

            email.setStatus(EmailStatus.FAILED);
            email.setLastError(exception.getMessage());

            emailMessageRepository.save(email);

            log.error(
                    "Email {} delivery failed: {}",
                    emailMessageId,
                    exception.getMessage()
            );

            throw new IllegalStateException(
                    "Mail provider failed to deliver email",
                    exception
            );
        }
    }
}
