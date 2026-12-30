package com.growfin.email.service;

import com.growfin.email.dto.EmailOperationResponse;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.entity.EmailTransitionAudit;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.EmailNotClaimableException;
import com.growfin.email.exception.ForbiddenOperationException;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.messaging.EmailEvent;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTransitionAuditRepository;
import com.growfin.email.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class EmailStateTransitionService {

    public static final int MAX_RETRIES = 5;

    private final EmailMessageRepository emailMessageRepository;
    private final EmailTransitionAuditRepository auditRepository;
    private final UserRepository userRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public EmailMessage claimForProcessing(Long emailId) {
        EmailMessage email = findForUpdate(emailId);
        if (email.getStatus() != EmailStatus.QUEUED) {
            throw new EmailNotClaimableException(
                    "Email " + emailId + " is not queued"
            );
        }
        transition(email, EmailStatus.PROCESSING, "PROCESS", "Worker claimed email");
        email.setAttemptCount(email.getAttemptCount() + 1);
        return emailMessageRepository.save(email);
    }

    @Transactional
    public EmailMessage markSent(Long emailId) {
        EmailMessage email = findForUpdate(emailId);
        requireStatus(email, EmailStatus.PROCESSING);
        transition(email, EmailStatus.SENT, "DELIVER", "Email sent successfully");
        email.setSentAt(LocalDateTime.now());
        email.setLastError(null);
        return emailMessageRepository.save(email);
    }

    @Transactional
    public EmailMessage markFailedForRetry(Long emailId, String reason) {
        EmailMessage email = findForUpdate(emailId);
        requireStatus(email, EmailStatus.PROCESSING);
        transition(email, EmailStatus.FAILED, "PROVIDER_FAILURE", reason);
        email.setLastError(reason);
        email.setFailedAt(LocalDateTime.now());
        emailMessageRepository.save(email);

        transition(email, EmailStatus.QUEUED, "RETRY_SCHEDULE",
                "Scheduled bounded automatic retry");
        email.setRetryCount(email.getRetryCount() + 1);
        return emailMessageRepository.save(email);
    }

    @Transactional
    public EmailOperationResponse cancel(Long emailId, String reason) {
        EmailMessage email = findForUpdate(emailId);
        enforceUserOwnership(email);
        requireStatus(email, EmailStatus.QUEUED);
        Actor actor = currentActor();
        transition(email, EmailStatus.CANCELLED, "CANCEL",
                reason == null || reason.isBlank()
                        ? "Cancelled by operator"
                        : reason);
        email.setCancelledAt(LocalDateTime.now());
        email.setCancelledBy(actor.email());
        emailMessageRepository.save(email);
        return new EmailOperationResponse(
                email.getId(),
                email.getStatus(),
                "CANCEL"
        );
    }

    @Transactional
    public EmailOperationResponse retry(Long emailId, String reason) {
        EmailMessage email = findForUpdate(emailId);
        enforceUserOwnership(email);
        requireStatus(email, EmailStatus.FAILED);
        if (email.getRetryCount() >= MAX_RETRIES) {
            throw new InvalidStateException(
                    "Email " + emailId
                            + " has reached the configured retry limit"
            );
        }
        transition(email, EmailStatus.QUEUED, "RETRY",
                reason == null || reason.isBlank()
                        ? "Manual retry requested"
                        : reason);
        email.setRetryCount(email.getRetryCount() + 1);
        emailMessageRepository.save(email);

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setEventType("EMAIL_SEND");
        try {
            outboxEvent.setPayload(objectMapper.writeValueAsString(
                    new EmailEvent(
                            email.getId(),
                            "EMAIL_SEND",
                            email.getRetryCount()
                    )
            ));
        } catch (Exception exception) {
            throw new InvalidStateException(
                    "Unable to create retry outbox event",
                    exception
            );
        }

        outboxEvent.setStatus("PENDING");
        outboxEvent.setPublishAttempts(0);
        outboxEventRepository.save(outboxEvent);

        return new EmailOperationResponse(
                email.getId(),
                email.getStatus(),
                "RETRY"
        );
    }

    @Transactional
    public EmailMessage markPermanentlyFailed(Long emailId, String reason) {
        EmailMessage email = findForUpdate(emailId);
        requireStatus(email, EmailStatus.QUEUED);
        transition(
                email,
                EmailStatus.FAILED,
                "PERMANENT_FAILURE",
                reason
        );
        email.setLastError(reason);
        email.setFailedAt(LocalDateTime.now());
        return emailMessageRepository.save(email);
    }

    private EmailMessage findForUpdate(Long emailId) {
        return emailMessageRepository.findByIdForUpdate(emailId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Email not found with id: " + emailId));
    }

    private void requireStatus(EmailMessage email, EmailStatus status) {
        if (email.getStatus() != status) {
            throw new InvalidStateException(
                    "Email " + email.getId()
                            + " cannot transition from " + email.getStatus()
                            + " to " + status);
        }
    }

    private void transition(
            EmailMessage email,
            EmailStatus newStatus,
            String operation,
            String reason
    ) {
        EmailStatus previousStatus = email.getStatus();
        email.setStatus(newStatus);

        EmailTransitionAudit audit = new EmailTransitionAudit();
        audit.setEmailId(email.getId());
        audit.setPreviousStatus(previousStatus);
        audit.setNewStatus(newStatus);
        audit.setOperationType(operation);
        audit.setReason(reason);
        Actor actor = currentActor();
        audit.setActorEmail(actor.email());
        audit.setActorUserId(actor.userId());
        auditRepository.save(audit);
    }

    private Actor currentActor() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return new Actor(null, null);
        }

        String email = authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getSubject()
                : authentication.getName();

        if (email == null || email.isBlank()) {
            return new Actor(null, null);
        }

        return userRepository.findByEmail(email)
                .map(user -> new Actor(user.getId(), user.getEmail()))
                .orElse(new Actor(null, email));
    }

    private void enforceUserOwnership(EmailMessage email) {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || authentication.getAuthorities().stream()
                .noneMatch(authority ->
                        "ROLE_USER".equals(authority.getAuthority()))) {
            return;
        }

        String actorEmail = authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getSubject()
                : authentication.getName();

        if (actorEmail == null
                || email.getOwnerEmail() == null
                || !actorEmail.equals(email.getOwnerEmail())) {
            throw new ForbiddenOperationException(
                    "Email not found with id: " + email.getId()
            );
        }
    }

    private record Actor(Long userId, String email) {
    }
}
