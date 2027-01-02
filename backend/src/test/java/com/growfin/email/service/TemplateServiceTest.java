
package com.growfin.email.service;

import com.growfin.email.dto.CreateTemplateRequest;
import com.growfin.email.dto.TemplateResponse;
import com.growfin.email.entity.EmailTemplate;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTemplateRepository;
import com.growfin.email.exception.DuplicateResourceException;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TemplateServiceTest {

    @Mock
    private EmailTemplateRepository templateRepository;

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @InjectMocks
    private TemplateService templateService;

    private CreateTemplateRequest request;
    private EmailTemplate template;

    @BeforeEach
    void setUp() {
        request = new CreateTemplateRequest(
                "Welcome",
                "Welcome {{name}}",
                "<h1>Hello {{name}}</h1>"
        );

        template = new EmailTemplate();
        template.setId(1L);
        template.setName("Welcome");
        template.setSubject("Welcome {{name}}");
        template.setHtmlBody("<h1>Hello {{name}}</h1>");
    }

    @Test
    void shouldCreateTemplate() {
        when(templateRepository.existsByName("Welcome"))
                .thenReturn(false);
        when(templateRepository.save(any(EmailTemplate.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TemplateResponse response =
                templateService.createTemplate(request);

        assertEquals("Welcome", response.name());
        assertEquals("Welcome {{name}}", response.subject());
        assertEquals("<h1>Hello {{name}}</h1>", response.htmlBody());
        verify(templateRepository).save(any(EmailTemplate.class));
    }

    @Test
    void shouldRejectDuplicateTemplateName() {
        when(templateRepository.existsByName("Welcome"))
                .thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> templateService.createTemplate(request)
        );

        verify(templateRepository, never()).save(any());
    }

    @Test
    void shouldReturnAllTemplates() {
        when(templateRepository.findAll())
                .thenReturn(List.of(template));

        List<TemplateResponse> responses =
                templateService.getAllTemplates();

        assertEquals(1, responses.size());
        assertEquals("Welcome", responses.get(0).name());
    }

    @Test
    void shouldReturnTemplateById() {
        when(templateRepository.findById(1L))
                .thenReturn(Optional.of(template));

        TemplateResponse response =
                templateService.getTemplateById(1L);

        assertEquals(1L, response.id());
        assertEquals("Welcome", response.name());
    }

    @Test
    void shouldRejectUnknownTemplateId() {
        when(templateRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> templateService.getTemplateById(99L)
        );
    }

    @Test
    void shouldUpdateTemplate() {
        CreateTemplateRequest updateRequest =
                new CreateTemplateRequest(
                        "Updated Welcome",
                        "Hi {{name}}",
                        "<p>Welcome {{name}}</p>"
                );

        when(templateRepository.findById(1L))
                .thenReturn(Optional.of(template));
        when(templateRepository.findByName("Updated Welcome"))
                .thenReturn(Optional.empty());
        when(templateRepository.save(any(EmailTemplate.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TemplateResponse response =
                templateService.updateTemplate(1L, updateRequest);

        assertEquals("Updated Welcome", response.name());
        assertEquals("Hi {{name}}", response.subject());
        assertEquals("<p>Welcome {{name}}</p>", response.htmlBody());
    }

    @Test
    void shouldRejectUpdatingTemplateWithAnotherTemplatesName() {
        EmailTemplate other = new EmailTemplate();
        other.setId(2L);
        other.setName("Existing Name");

        CreateTemplateRequest updateRequest = new CreateTemplateRequest(
                "Existing Name",
                "Hi {{name}}",
                "<p>Body</p>"
        );

        when(templateRepository.findById(1L))
                .thenReturn(Optional.of(template));
        when(templateRepository.findByName("Existing Name"))
                .thenReturn(Optional.of(other));

        assertThrows(
                DuplicateResourceException.class,
                () -> templateService.updateTemplate(1L, updateRequest)
        );

        verify(templateRepository, never()).save(any());
    }

    @Test
    void shouldAllowUpdatingTemplateKeepingSameName() {
        CreateTemplateRequest updateRequest = new CreateTemplateRequest(
                "Welcome",
                "Updated Subject",
                "<p>Updated Body</p>"
        );

        when(templateRepository.findById(1L))
                .thenReturn(Optional.of(template));
        when(templateRepository.findByName("Welcome"))
                .thenReturn(Optional.of(template));
        when(templateRepository.save(any(EmailTemplate.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TemplateResponse response =
                templateService.updateTemplate(1L, updateRequest);

        assertEquals("Updated Subject", response.subject());
        assertEquals("<p>Updated Body</p>", response.htmlBody());
    }

    @Test
    void shouldPreventDeletingTemplateWithSentEmails() {
        when(templateRepository.findById(1L))
                .thenReturn(Optional.of(template));
        when(emailMessageRepository.existsByTemplateIdAndStatus(
                1L, EmailStatus.SENT))
                .thenReturn(true);

        assertThrows(
                InvalidStateException.class,
                () -> templateService.deleteTemplate(1L)
        );

        verify(templateRepository, never()).delete(any(EmailTemplate.class));
    }

    @Test
    void shouldDeleteTemplateWithoutSentEmails() {
        when(templateRepository.findById(1L))
                .thenReturn(Optional.of(template));
        when(emailMessageRepository.existsByTemplateIdAndStatus(
                1L, EmailStatus.SENT))
                .thenReturn(false);

        assertDoesNotThrow(() -> templateService.deleteTemplate(1L));

        verify(templateRepository).delete(template);
    }
}
