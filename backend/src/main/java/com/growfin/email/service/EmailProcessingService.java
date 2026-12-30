
package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.exception.EmailNotClaimableException;
import com.growfin.email.exception.EmailPostSendPersistenceException;
import com.growfin.email.messaging.MailProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailProcessingService {

    private final MailProvider mailProvider;
    private final EmailStateTransitionService stateTransitionService;

    public void processEmail(Long emailMessageId) {

        EmailMessage email;
        try {
            email = stateTransitionService.claimForProcessing(emailMessageId);
        } catch (EmailNotClaimableException exception) {
            log.info(
                    "Email {} was already claimed or is not queued. Skipping.",
                    emailMessageId
            );
            return;
        }

        try {
            mailProvider.send(
                    email.getRecipient(),
                    email.getSubject(),
                    email.getRenderedBody()
            );
        } catch (RuntimeException exception) {

            log.error(
                    "Email {} provider delivery failed: {}",
                    emailMessageId,
                    exception.getMessage()
            );

            throw new IllegalStateException(
                    "Mail provider failed to deliver email",
                    exception
            );
        }

        try {
            stateTransitionService.markSent(emailMessageId);
            log.info("Email {} sent successfully.", emailMessageId);
        } catch (RuntimeException exception) {
            throw new EmailPostSendPersistenceException(
                    "Email provider send succeeded, but persisted state "
                            + "could not be updated",
                    exception
            );
        }
    }
}
