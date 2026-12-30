package com.growfin.email.messaging;

import com.growfin.email.exception.EmailPostSendPersistenceException;
import com.growfin.email.service.EmailFailureService;
import com.growfin.email.service.EmailProcessingService;
import com.growfin.email.service.EmailRetryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailConsumer {

    private final EmailProcessingService emailProcessingService;
    private final EmailFailureService emailFailureService;
    private final EmailRetryService emailRetryService;

    @RabbitListener(queues = "email.queue")
    public void consume(EmailEvent event) {

        Long emailMessageId = event.emailMessageId();

        log.info("Processing email ID: {}", emailMessageId);

        try {
            emailProcessingService.processEmail(emailMessageId);

        } catch (EmailPostSendPersistenceException exception) {
            log.error(
                    "Email {} was sent, but its persisted state could not be "
                            + "updated. Manual reconciliation is required.",
                    emailMessageId,
                    exception
            );

        } catch (Exception exception) {

            int retryCount = emailFailureService.recordFailure(
                    emailMessageId,
                    exception.getMessage()
            );

            log.error(
                    "Email {} failed. Persistent retry count: {}",
                    emailMessageId,
                    retryCount,
                    exception
            );

            EmailEvent retryEvent = new EmailEvent(
                    emailMessageId,
                    event.eventType(),
                    retryCount
            );

            emailRetryService.handleFailure(retryEvent);
        }
    }
}
