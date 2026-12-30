
package com.growfin.email.outbox;

import com.growfin.email.config.RabbitMQConfig;
import com.growfin.email.messaging.EmailEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 2000)
    public void publishPendingEvents() {

        List<OutboxEvent> events =
                outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc("PENDING");

        for (OutboxEvent event : events) {

            try {
                EmailEvent emailEvent =
                        objectMapper.readValue(
                                event.getPayload(),
                                EmailEvent.class
                        );

                CorrelationData correlationData =
                        new CorrelationData("outbox-" + event.getId());

                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EMAIL_EXCHANGE,
                        RabbitMQConfig.EMAIL_ROUTING_KEY,
                        emailEvent,
                        correlationData
                );

                CorrelationData.Confirm confirm =
                        correlationData.getFuture().get(5, TimeUnit.SECONDS);

                if (!confirm.ack()) {
                    recordFailure(
                            event,
                            "RabbitMQ rejected message: " + confirm.reason()
                    );
                    continue;
                }

                if (correlationData.getReturned() != null) {
                    recordFailure(
                            event,
                            "RabbitMQ returned message: "
                                    + correlationData.getReturned().getReplyText()
                    );
                    continue;
                }

                event.setStatus("PUBLISHED");
                event.setPublishedAt(LocalDateTime.now());
                event.setPublishAttempts(event.getPublishAttempts() + 1);

                outboxEventRepository.save(event);

                log.info("Published outbox event {}", event.getId());

            } catch (Exception exception) {

                log.error(
                        "Outbox publishing failed for event {}",
                        event.getId(),
                        exception
                );

                recordFailure(
                        event,
                        exception.getMessage() != null
                                ? exception.getMessage()
                                : "Unknown publishing error"
                );
            }
        }
    }

    private void recordFailure(OutboxEvent event, String reason) {

        event.setPublishAttempts(event.getPublishAttempts() + 1);
        event.setStatus("PENDING");

        outboxEventRepository.save(event);

        log.error(
                "Failed to publish outbox event {}: {}",
                event.getId(),
                reason
        );
    }
}
