package com.growfin.email.service;

import com.growfin.email.dto.SendEmailRequest;
import com.growfin.email.dto.SendEmailResponse;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.entity.EmailTemplate;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.enums.EmailSourceType;
import com.growfin.email.dto.TestEmailRequest;
import com.growfin.email.dto.TestEmailResponse;
import com.growfin.email.exception.InvalidInputException;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.messaging.EmailEvent;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import com.growfin.email.dto.EmailHistoryResponse;
import com.growfin.email.dto.EmailDetailResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final EmailMessageRepository emailMessageRepository;
    private final EmailTemplateRepository emailTemplateRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final TemplateRenderer templateRenderer;
    private final ObjectMapper objectMapper;

    @Transactional
    public SendEmailResponse sendEmail(SendEmailRequest request) {

        EmailTemplate template;
        if (request.templateName() != null
                && !request.templateName().isBlank()) {
            template = emailTemplateRepository
                    .findByName(request.templateName().trim())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Template not found with name: "
                                            + request.templateName()));
        } else {
            template = emailTemplateRepository
                    .findById(request.templateId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Template not found with id: "
                                            + request.templateId()));
        }

        String renderedSubject = templateRenderer.render(
                template.getSubject(),
                request.variables()
        );

        String renderedBody = templateRenderer.render(
                template.getHtmlBody(),
                request.variables()
        );

        EmailMessage emailMessage = new EmailMessage();
        emailMessage.setRecipient(request.recipient());
        emailMessage.setSubject(renderedSubject);
        emailMessage.setTemplateId(template.getId());
        emailMessage.setRenderedBody(renderedBody);
        emailMessage.setStatus(EmailStatus.QUEUED);
        emailMessage.setAttemptCount(0);
        emailMessage.setOwnerEmail(currentSubject());

        EmailMessage savedEmail =
                emailMessageRepository.save(emailMessage);

        EmailEvent emailEvent = new EmailEvent(
                savedEmail.getId(),
                "EMAIL_SEND",
                0
        );

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setEventType("EMAIL_SEND");

        try {
            outboxEvent.setPayload(
                    objectMapper.writeValueAsString(emailEvent));
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to create email outbox event", exception);
        }

        outboxEvent.setStatus("PENDING");
        outboxEvent.setPublishAttempts(0);

        outboxEventRepository.save(outboxEvent);

        return new SendEmailResponse(
                savedEmail.getId(),
                savedEmail.getStatus()
        );
    }

    @Transactional
    public TestEmailResponse sendTestEmail(TestEmailRequest request) {
        EmailTemplate template = resolveTemplate(
                request.templateName(),
                request.templateId()
        );

        String renderedSubject = templateRenderer.render(
                template.getSubject(),
                request.variables()
        );
        String renderedBody = templateRenderer.render(
                template.getHtmlBody(),
                request.variables()
        );

        EmailMessage emailMessage = new EmailMessage();
        emailMessage.setRecipient(request.recipient());
        emailMessage.setSubject(renderedSubject);
        emailMessage.setTemplateId(template.getId());
        emailMessage.setRenderedBody(renderedBody);
        emailMessage.setStatus(EmailStatus.QUEUED);
        emailMessage.setSourceType(EmailSourceType.TEST);
        emailMessage.setAttemptCount(0);
        emailMessage.setOwnerEmail(currentSubject());

        EmailMessage savedEmail =
                emailMessageRepository.save(emailMessage);

        EmailEvent emailEvent = new EmailEvent(
                savedEmail.getId(),
                "EMAIL_SEND",
                0
        );
        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setEventType("EMAIL_SEND");
        try {
            outboxEvent.setPayload(
                    objectMapper.writeValueAsString(emailEvent)
            );
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to create test email outbox event",
                    exception
            );
        }
        outboxEvent.setStatus("PENDING");
        outboxEvent.setPublishAttempts(0);
        outboxEventRepository.save(outboxEvent);

        return new TestEmailResponse(
                savedEmail.getId(),
                savedEmail.getStatus(),
                true
        );
    }

    private EmailTemplate resolveTemplate(
            String templateName,
            Long templateId
    ) {
        if (templateName != null && !templateName.isBlank()) {
            return emailTemplateRepository.findByName(templateName.trim())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Template not found with name: "
                                            + templateName));
        }
        return emailTemplateRepository.findById(templateId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Template not found with id: " + templateId));
    }

    @Transactional(readOnly = true)
    public Page<EmailHistoryResponse> getEmailHistory(
            EmailStatus status,
            String recipient,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidInputException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new InvalidInputException(
                    "fromDate must be before or equal to toDate"
            );
        }

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        String normalizedRecipient =
                recipient == null || recipient.isBlank()
                        ? null
                        : recipient.trim();

        Page<EmailMessage> emails;
        if (isCurrentUser()) {
            emails = emailMessageRepository.searchEmailsForOwner(
                    currentSubject(),
                    status,
                    normalizedRecipient,
                    fromDate,
                    toDate,
                    pageable
            );
        } else {
            emails = emailMessageRepository.searchEmails(
                    status,
                    normalizedRecipient,
                    fromDate,
                    toDate,
                    pageable
            );
        }

        return emails.map(email -> new EmailHistoryResponse(
                email.getId(),
                email.getRecipient(),
                email.getSubject(),
                email.getStatus(),
                email.getAttemptCount(),
                email.getRetryCount(),
                email.getCreatedAt(),
                email.getSentAt()
        ));
    }

    @Transactional(readOnly = true)
    public EmailDetailResponse getEmailDetails(Long id) {
        EmailMessage email;
        if (isCurrentUser()) {
            email = emailMessageRepository
                    .findByIdAndOwnerEmail(id, currentSubject())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Email not found with id: " + id
                            ));
        } else {
            email = emailMessageRepository.findById(id)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Email not found with id: " + id
                            ));
        }

        return new EmailDetailResponse(
                email.getId(),
                email.getRecipient(),
                email.getSubject(),
                email.getTemplateId(),
                email.getRenderedBody(),
                email.getStatus(),
                email.getAttemptCount(),
                email.getRetryCount(),
                email.getLastError(),
                email.getCreatedAt(),
                email.getUpdatedAt(),
                email.getSentAt()
        );
    }

    private boolean isCurrentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_USER".equals(authority.getAuthority()));
    }

    private String currentSubject() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return null;
        }
        return jwt.getSubject();
    }

}