package com.growfin.email.service;

import com.growfin.email.dto.SendEmailRequest;
import com.growfin.email.dto.SendEmailResponse;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.entity.EmailTemplate;
import com.growfin.email.enums.EmailStatus;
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

        EmailTemplate template = emailTemplateRepository
                .findById(request.templateId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Template not found with id: "
                                        + request.templateId()));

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
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException(
                    "fromDate must be before or equal to toDate"
            );
        }

        Page<EmailMessage> emails = emailMessageRepository.searchEmails(
                status,
                recipient == null || recipient.isBlank() ? null : recipient.trim(),
                fromDate,
                toDate,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        );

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
        EmailMessage email = emailMessageRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Email not found with id: " + id)
                );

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

}