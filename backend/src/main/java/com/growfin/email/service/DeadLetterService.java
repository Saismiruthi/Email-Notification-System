
package com.growfin.email.service;

import com.growfin.email.dto.DeadLetterResponse;
import com.growfin.email.entity.DeadLetterMessage;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.messaging.EmailEvent;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.DeadLetterMessageRepository;
import com.growfin.email.repository.EmailMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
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
    private final EmailStateTransitionService stateTransitionService;
    private final DlqReplayAuditService replayAuditService;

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
        stateTransitionService.markPermanentlyFailed(
                emailMessageId,
                reason
        );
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
                        new ResourceNotFoundException(
                                "Dead letter message not found with id: " + id));

        return toResponse(message);
    }

    @Transactional
    public DeadLetterResponse replayDeadLetter(Long id) {

        DeadLetterMessage deadLetterMessage =
                deadLetterMessageRepository.findByIdForUpdate(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Dead letter message not found with id: " + id));

        String actor = currentActor();
        LocalDateTime requestedAt = LocalDateTime.now();
        deadLetterMessage.setReplayRequestedBy(actor);
        deadLetterMessage.setReplayRequestedAt(requestedAt);

        if (!"PENDING".equals(deadLetterMessage.getStatus())) {
            replayAuditService.recordFailure(
                    deadLetterMessage.getId(),
                    deadLetterMessage.getEmailMessageId(),
                    actor,
                    requestedAt,
                    "Dead letter is not pending",
                    null
            );
            throw new InvalidStateException(
                    "This dead letter message has already been replayed or is being processed."
            );
        }

        EmailMessage email = emailMessageRepository
                .findByIdForUpdate(deadLetterMessage.getEmailMessageId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Original email not found"));

        if (email.getStatus() != EmailStatus.FAILED) {
            replayAuditService.recordFailure(
                    deadLetterMessage.getId(),
                    email.getId(),
                    actor,
                    requestedAt,
                    "Only failed emails can be replayed",
                    null
            );
            throw new InvalidStateException(
                    "Only failed emails can be replayed."
            );
        }

        EmailEvent replayEvent = new EmailEvent(
                email.getId(),
                "EMAIL_SEND",
                email.getRetryCount()
        );

        OutboxEvent outboxEvent = null;
        try {
            outboxEvent = new OutboxEvent();

            outboxEvent.setEventType("EMAIL_SEND");
            outboxEvent.setPayload(
                    objectMapper.writeValueAsString(replayEvent)
            );
            outboxEvent.setStatus("PENDING");
            outboxEvent.setPublishAttempts(0);

            outboxEvent = outboxEventRepository.save(outboxEvent);
            deadLetterMessage.setReplayOutboxEventId(outboxEvent.getId());

        } catch (Exception exception) {
            replayAuditService.recordFailure(
                        deadLetterMessage.getId(),
                        email.getId(),
                        actor,
                        requestedAt,
                        exception.getMessage(),
                        outboxEvent == null ? null : outboxEvent.getId()
            );
            throw new IllegalStateException(
                    "Could not create replay event",
                    exception
            );
        }

        email.setStatus(EmailStatus.QUEUED);
        email.setLastError(null);
        emailMessageRepository.save(email);

        deadLetterMessage.setStatus("REPLAYED");
        deadLetterMessage.setReplayCount(
                deadLetterMessage.getReplayCount() + 1
        );
        deadLetterMessage.setLastReplayedAt(LocalDateTime.now());
        deadLetterMessage.setReplayOutcome("SUCCESS");

        deadLetterMessageRepository.save(deadLetterMessage);

        replayAuditService.recordSuccess(
                deadLetterMessage.getId(),
                email.getId(),
                actor,
                requestedAt,
                outboxEvent.getId()
        );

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
                message.getLastReplayedAt(),
                message.getReplayRequestedBy(),
                message.getReplayRequestedAt(),
                message.getReplayOutcome(),
                message.getReplayOutboxEventId()
        );
    }

    private String currentActor() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return authentication.getName();
    }
}
