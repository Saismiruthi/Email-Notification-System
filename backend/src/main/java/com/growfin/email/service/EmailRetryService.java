package com.growfin.email.service;

import com.growfin.email.config.RabbitMQConfig;
import com.growfin.email.messaging.EmailEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailRetryService {

    private final RabbitTemplate rabbitTemplate;
    private final DeadLetterService deadLetterService;

    public void handleFailure(EmailEvent event) {

        int retryCount = event.retryCount();

        if (retryCount <= EmailStateTransitionService.MAX_RETRIES) {

            publishAndConfirm(
                    RabbitMQConfig.EMAIL_EXCHANGE,
                    RabbitMQConfig.EMAIL_RETRY_ROUTING_KEY,
                    event
            );

            log.info(
                    "Email {} scheduled for retry {} of {}",
                    event.emailMessageId(),
                    retryCount,
                    EmailStateTransitionService.MAX_RETRIES
            );

        } else {

            String reason = "Maximum retry attempts exceeded";

            deadLetterService.recordDeadLetter(event, reason);

            publishAndConfirm(
                    RabbitMQConfig.EMAIL_DLX,
                    RabbitMQConfig.EMAIL_DLQ_ROUTING_KEY,
                    event
            );

            // Mark email FAILED only after RabbitMQ confirms DLQ publishing.
            deadLetterService.markEmailPermanentlyFailed(
                    event.emailMessageId(),
                    reason
            );

            log.error(
                    "Email {} exhausted retries and moved to DLQ",
                    event.emailMessageId()
            );
        }
    }

    private void publishAndConfirm(
            String exchange,
            String routingKey,
            EmailEvent event
    ) {
        try {
            CorrelationData correlationData =
                    new CorrelationData(
                            "email-" + event.emailMessageId()
                                    + "-retry-" + event.retryCount()
                    );

            rabbitTemplate.convertAndSend(
                    exchange,
                    routingKey,
                    event,
                    correlationData
            );

            CorrelationData.Confirm confirm =
                    correlationData.getFuture().get(5, TimeUnit.SECONDS);

            if (!confirm.ack()) {
                throw new IllegalStateException(
                        "RabbitMQ did not confirm message: "
                                + confirm.reason()
                );
            }

            if (correlationData.getReturned() != null) {
                throw new IllegalStateException(
                        "RabbitMQ could not route the message: "
                                + correlationData.getReturned().getReplyText()
                );
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Failed to publish retry/DLQ message for email "
                            + event.emailMessageId(),
                    exception
            );
        }
    }
}
