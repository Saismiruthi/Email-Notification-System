
package com.growfin.email.service;

import com.growfin.email.dto.DeadLetterResponse;
import com.growfin.email.entity.DeadLetterMessage;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.messaging.EmailEvent;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.DeadLetterMessageRepository;
import com.growfin.email.repository.EmailMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeadLetterService {

    private final DeadLetterMessageRepository deadLetterMessageRepository;
    private final EmailMessageRepository emailMessageRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void recordDeadLetter(EmailEvent event, String failureReason) {

        DeadLetterMessage deadLetterMessage =
                deadLetterMessageRepository
                        .findByEmailMessageId(event.emailMessageId())
                        .orElseGet(DeadLetterMessage::new);

        deadLetterMessage.setEmailMessageId(event.emailMessageId());
        deadLetterMessage.setEventType(event.eventType());
        deadLetterMessage.setStatus("PENDING");
        deadLetterMessage.setFailureReason(failureReason);

        if (deadLetterMessage.getReplayCount() == null) {
            deadLetterMessage.setReplayCount(0);
        }

        deadLetterMessage.setCreatedAt(java.time.LocalDateTime.now());

        deadLetterMessageRepository.save(deadLetterMessage);
    }


    @Transactional
    public void markEmailPermanentlyFailed(Long emailMessageId, String reason) {

        EmailMessage email = emailMessageRepository
                .findById(emailMessageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Email not found: " + emailMessageId));

        email.setStatus(EmailStatus.FAILED);
        email.setLastError(reason);

        emailMessageRepository.save(email);
    }

    @Transactional(readOnly = true)
    public List<DeadLetterResponse> getAllDeadLetters() {

        return deadLetterMessageRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DeadLetterResponse getDeadLetterById(Long id) {

        DeadLetterMessage message = deadLetterMessageRepository
                .findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Dead letter message not found with id: " + id));

        return toResponse(message);
    }

    @Transactional
    public DeadLetterResponse replayDeadLetter(Long id) {

        DeadLetterMessage deadLetterMessage =
                deadLetterMessageRepository.findByIdForUpdate(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Dead letter message not found with id: " + id));

        if (!"PENDING".equals(deadLetterMessage.getStatus())) {
            throw new IllegalStateException(
                    "This dead letter message has already been replayed or is being processed."
            );
        }

        EmailMessage email = emailMessageRepository
                .findById(deadLetterMessage.getEmailMessageId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Original email not found"));

        if (email.getStatus() == EmailStatus.SENT) {
            throw new IllegalStateException(
                    "A successfully sent email cannot be replayed."
            );
        }

        email.setStatus(EmailStatus.QUEUED);
        email.setRetryCount(0);
        email.setLastError(null);

        emailMessageRepository.save(email);

        EmailEvent replayEvent = new EmailEvent(
                email.getId(),
                "EMAIL_SEND",
                0
        );

        try {
            OutboxEvent outboxEvent = new OutboxEvent();

            outboxEvent.setEventType("EMAIL_SEND");
            outboxEvent.setPayload(
                    objectMapper.writeValueAsString(replayEvent)
            );
            outboxEvent.setStatus("PENDING");
            outboxEvent.setPublishAttempts(0);

            outboxEventRepository.save(outboxEvent);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Could not create replay event",
                    exception
            );
        }

        deadLetterMessage.setStatus("REPLAYED");
        deadLetterMessage.setReplayCount(
                deadLetterMessage.getReplayCount() + 1
        );
        deadLetterMessage.setLastReplayedAt(LocalDateTime.now());

        deadLetterMessageRepository.save(deadLetterMessage);

        return toResponse(deadLetterMessage);
    }

    private DeadLetterResponse toResponse(DeadLetterMessage message) {

        return new DeadLetterResponse(
                message.getId(),
                message.getEmailMessageId(),
                message.getEventType(),
                message.getStatus(),
                message.getFailureReason(),
                message.getReplayCount(),
                message.getCreatedAt(),
                message.getLastReplayedAt()
        );
    }
}
