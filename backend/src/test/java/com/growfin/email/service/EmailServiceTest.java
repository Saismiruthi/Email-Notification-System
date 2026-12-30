
package com.growfin.email.service;

import com.growfin.email.dto.SendEmailRequest;
import com.growfin.email.dto.SendEmailResponse;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.entity.EmailTemplate;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @Mock
    private EmailTemplateRepository emailTemplateRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private TemplateRenderer templateRenderer;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private EmailService emailService;

    private SendEmailRequest request;
    private EmailTemplate template;

    @BeforeEach
    void setUp() {
        request = new SendEmailRequest(
                "customer@example.com",
                1L,
                Map.of("name", "John", "orderId", "ORD-101")
        );

        template = new EmailTemplate();
        template.setId(1L);
        template.setName("Order Confirmation");
        template.setSubject("Hello {{name}}, order {{orderId}}");
        template.setHtmlBody("<h1>Order {{orderId}}</h1>");
    }

    @Test
    void shouldSaveEmailAndOutboxEvent() throws Exception {
        when(emailTemplateRepository.findById(1L))
                .thenReturn(Optional.of(template));

        when(templateRenderer.render(
                template.getSubject(), request.variables()))
                .thenReturn("Hello John, order ORD-101");

        when(templateRenderer.render(
                template.getHtmlBody(), request.variables()))
                .thenReturn("<h1>Order ORD-101</h1>");

        when(emailMessageRepository.save(any(EmailMessage.class)))
                .thenAnswer(invocation -> {
                    EmailMessage email = invocation.getArgument(0);
                    email.setId(10L);
                    return email;
                });

        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":10,\"eventType\":\"EMAIL_SEND\",\"retryCount\":0}");

        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SendEmailResponse response = emailService.sendEmail(request);

        assertEquals(10L, response.id());
        assertEquals(EmailStatus.QUEUED, response.status());

        verify(emailMessageRepository).save(any(EmailMessage.class));
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    void shouldRejectUnknownTemplate() {
        when(emailTemplateRepository.findById(99L))
                .thenReturn(Optional.empty());

        SendEmailRequest invalidRequest = new SendEmailRequest(
                "customer@example.com",
                99L,
                Map.of()
        );

        assertThrows(
                ResourceNotFoundException.class,
                () -> emailService.sendEmail(invalidRequest)
        );

        verify(emailMessageRepository, never()).save(any());
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void shouldFailWhenOutboxSerializationFails() throws Exception {
        when(emailTemplateRepository.findById(1L))
                .thenReturn(Optional.of(template));

        when(templateRenderer.render(
                template.getSubject(), request.variables()))
                .thenReturn("Hello John, order ORD-101");

        when(templateRenderer.render(
                template.getHtmlBody(), request.variables()))
                .thenReturn("<h1>Order ORD-101</h1>");

        when(emailMessageRepository.save(any(EmailMessage.class)))
                .thenAnswer(invocation -> {
                    EmailMessage email = invocation.getArgument(0);
                    email.setId(10L);
                    return email;
                });

        when(objectMapper.writeValueAsString(any()))
                .thenThrow(new RuntimeException("Serialization failed"));

        assertThrows(
                IllegalStateException.class,
                () -> emailService.sendEmail(request)
        );

        verify(outboxEventRepository, never()).save(any());
    }
}
