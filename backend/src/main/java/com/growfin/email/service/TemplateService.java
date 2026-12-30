package com.growfin.email.service;

import com.growfin.email.dto.CreateTemplateRequest;
import com.growfin.email.dto.TemplateResponse;
import com.growfin.email.entity.EmailTemplate;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.DuplicateResourceException;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TemplateService {

    private final EmailTemplateRepository templateRepository;
    private final EmailMessageRepository emailMessageRepository;

    @Transactional
    public TemplateResponse createTemplate(CreateTemplateRequest request) {

        if (templateRepository.existsByName(request.name())) {
            throw new DuplicateResourceException("Template name already exists");
        }

        EmailTemplate template = new EmailTemplate();
        template.setName(request.name());
        template.setSubject(request.subject());
        template.setHtmlBody(request.htmlBody());

        return mapToResponse(templateRepository.save(template));
    }

    @Transactional(readOnly = true)
    public List<TemplateResponse> getAllTemplates() {

        return templateRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TemplateResponse getTemplateById(Long id) {

        EmailTemplate template = findTemplate(id);
        return mapToResponse(template);
    }

    @Transactional
    public TemplateResponse updateTemplate(
            Long id,
            CreateTemplateRequest request) {

        EmailTemplate template = findTemplate(id);

        templateRepository.findByName(request.name())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException(
                            "Template name already exists");
                });

        template.setName(request.name());
        template.setSubject(request.subject());
        template.setHtmlBody(request.htmlBody());

        return mapToResponse(templateRepository.save(template));
    }

    @Transactional
    public void deleteTemplate(Long id) {

        EmailTemplate template = findTemplate(id);

        boolean hasSentEmails =
                emailMessageRepository.existsByTemplateIdAndStatus(
                        id, EmailStatus.SENT);

        if (hasSentEmails) {
            throw new InvalidStateException(
                    "Cannot delete a template that has sent emails");
        }

        templateRepository.delete(template);
    }

    private EmailTemplate findTemplate(Long id) {

        return templateRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Template not found with id: " + id));
    }

    private TemplateResponse mapToResponse(EmailTemplate template) {

        return new TemplateResponse(
                template.getId(),
                template.getName(),
                template.getSubject(),
                template.getHtmlBody(),
                template.getCreatedAt(),
                template.getUpdatedAt()
        );
    }
}