
package com.growfin.email.service;

import com.growfin.email.dto.EmailDetailResponse;
import com.growfin.email.dto.EmailHistoryResponse;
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
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTemplateRepository;
import com.growfin.email.dto.EmailHistoryCursor;
import com.growfin.email.dto.EmailHistoryCursorResponse;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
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

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldSaveEmailAndOutboxEvent() throws Exception {
        authenticate("owner@example.com", "ROLE_USER");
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

        ArgumentCaptor<EmailMessage> emailCaptor =
                ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailMessageRepository).save(emailCaptor.capture());
        EmailMessage savedEmail = emailCaptor.getValue();
        assertEquals("customer@example.com", savedEmail.getRecipient());
        assertEquals("Hello John, order ORD-101", savedEmail.getSubject());
        assertEquals(1L, savedEmail.getTemplateId());
        assertEquals("<h1>Order ORD-101</h1>", savedEmail.getRenderedBody());
        assertEquals(EmailStatus.QUEUED, savedEmail.getStatus());
        assertEquals(0, savedEmail.getAttemptCount());
        assertEquals("owner@example.com", savedEmail.getOwnerEmail());

        ArgumentCaptor<OutboxEvent> outboxCaptor =
                ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent savedOutbox = outboxCaptor.getValue();
        assertEquals("EMAIL_SEND", savedOutbox.getEventType());
        assertEquals(
                "{\"emailMessageId\":10,\"eventType\":\"EMAIL_SEND\",\"retryCount\":0}",
                savedOutbox.getPayload()
        );
        assertEquals("PENDING", savedOutbox.getStatus());
        assertEquals(0, savedOutbox.getPublishAttempts());
    }

    @Test
    void shouldSaveEmailByTemplateName() throws Exception {
        SendEmailRequest namedRequest = new SendEmailRequest(
                "customer@example.com",
                "  Order Confirmation  ",
                null,
                Map.of("name", "John")
        );
        when(emailTemplateRepository.findByName("Order Confirmation"))
                .thenReturn(Optional.of(template));
        when(templateRenderer.render(anyString(), eq(namedRequest.variables())))
                .thenReturn("Rendered");
        when(emailMessageRepository.save(any(EmailMessage.class)))
                .thenAnswer(invocation -> {
                    EmailMessage email = invocation.getArgument(0);
                    email.setId(15L);
                    return email;
                });
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":15}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SendEmailResponse response = emailService.sendEmail(namedRequest);

        assertEquals(15L, response.id());
        assertEquals(EmailStatus.QUEUED, response.status());
        verify(emailTemplateRepository).findByName("Order Confirmation");
    }

    @Test
    void shouldRejectUnknownTemplateNameInSendEmail() {
        when(emailTemplateRepository.findByName("Missing"))
                .thenReturn(Optional.empty());

        SendEmailRequest namedRequest = new SendEmailRequest(
                "customer@example.com",
                "Missing",
                null,
                Map.of()
        );

        assertThrows(
                ResourceNotFoundException.class,
                () -> emailService.sendEmail(namedRequest)
        );
        verifyNoInteractions(emailMessageRepository, outboxEventRepository);
    }

    @Test
    void shouldSaveTestEmailWithTestSourceAndOutboxEvent() throws Exception {
        authenticate("tester-owner@example.com", "ROLE_ADMIN");
        TestEmailRequest testRequest = new TestEmailRequest(
                "tester@example.com",
                "Order Confirmation",
                null,
                Map.of("name", "Tester")
        );
        when(emailTemplateRepository.findByName("Order Confirmation"))
                .thenReturn(Optional.of(template));
        when(templateRenderer.render(
                template.getSubject(),
                testRequest.variables()
        )).thenReturn("Test subject");
        when(templateRenderer.render(
                template.getHtmlBody(),
                testRequest.variables()
        )).thenReturn("<p>Test body</p>");
        when(emailMessageRepository.save(any(EmailMessage.class)))
                .thenAnswer(invocation -> {
                    EmailMessage email = invocation.getArgument(0);
                    email.setId(12L);
                    return email;
                });
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":12}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TestEmailResponse response =
                emailService.sendTestEmail(testRequest);

        assertEquals(12L, response.id());
        assertEquals(EmailStatus.QUEUED, response.status());
        assertTrue(response.testEmail());

        ArgumentCaptor<EmailMessage> emailCaptor =
                ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailMessageRepository).save(emailCaptor.capture());
        EmailMessage savedEmail = emailCaptor.getValue();
        assertEquals(EmailSourceType.TEST, savedEmail.getSourceType());
        assertEquals("tester@example.com", savedEmail.getRecipient());
        assertEquals("Test subject", savedEmail.getSubject());
        assertEquals(1L, savedEmail.getTemplateId());
        assertEquals("<p>Test body</p>", savedEmail.getRenderedBody());
        assertEquals(EmailStatus.QUEUED, savedEmail.getStatus());
        assertEquals(0, savedEmail.getAttemptCount());
        assertEquals("tester-owner@example.com", savedEmail.getOwnerEmail());

        ArgumentCaptor<OutboxEvent> outboxCaptor =
                ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent savedOutbox = outboxCaptor.getValue();
        assertEquals("EMAIL_SEND", savedOutbox.getEventType());
        assertEquals("{\"emailMessageId\":12}", savedOutbox.getPayload());
        assertEquals("PENDING", savedOutbox.getStatus());
        assertEquals(0, savedOutbox.getPublishAttempts());
    }

    @Test
    void shouldSaveTestEmailResolvedByTemplateId() throws Exception {
        TestEmailRequest testRequest = new TestEmailRequest(
                "tester@example.com",
                "   ",
                1L,
                Map.of("name", "Tester")
        );
        when(emailTemplateRepository.findById(1L))
                .thenReturn(Optional.of(template));
        when(templateRenderer.render(anyString(), eq(testRequest.variables())))
                .thenReturn("Rendered");
        when(emailMessageRepository.save(any(EmailMessage.class)))
                .thenAnswer(invocation -> {
                    EmailMessage email = invocation.getArgument(0);
                    email.setId(22L);
                    return email;
                });
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":22}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TestEmailResponse response = emailService.sendTestEmail(testRequest);

        assertEquals(22L, response.id());
        verify(emailTemplateRepository).findById(1L);
    }

    @Test
    void shouldRejectUnknownTemplateIdInTestEmail() {
        TestEmailRequest testRequest = new TestEmailRequest(
                "tester@example.com",
                null,
                99L,
                Map.of()
        );
        when(emailTemplateRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> emailService.sendTestEmail(testRequest)
        );
    }

    @Test
    void shouldFailWhenTestEmailOutboxSerializationFails() throws Exception {
        TestEmailRequest testRequest = new TestEmailRequest(
                "tester@example.com",
                "Order Confirmation",
                null,
                Map.of("name", "Tester")
        );
        when(emailTemplateRepository.findByName("Order Confirmation"))
                .thenReturn(Optional.of(template));
        when(templateRenderer.render(anyString(), anyMap()))
                .thenReturn("Rendered");
        when(emailMessageRepository.save(any(EmailMessage.class)))
                .thenAnswer(invocation -> {
                    EmailMessage email = invocation.getArgument(0);
                    email.setId(13L);
                    return email;
                });
        when(objectMapper.writeValueAsString(any()))
                .thenThrow(new RuntimeException("Serialization error"));

        assertThrows(
                IllegalStateException.class,
                () -> emailService.sendTestEmail(testRequest)
        );
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void shouldRejectTestEmailWithInvalidVariablesBeforePersistence() {
        TestEmailRequest testRequest = new TestEmailRequest(
                "tester@example.com",
                "Order Confirmation",
                null,
                Map.of()
        );
        when(emailTemplateRepository.findByName("Order Confirmation"))
                .thenReturn(Optional.of(template));
        when(templateRenderer.render(
                template.getSubject(),
                testRequest.variables()
        )).thenThrow(new com.growfin.email.exception.InvalidInputException(
                "Missing template variables"
        ));

        assertThrows(
                com.growfin.email.exception.InvalidInputException.class,
                () -> emailService.sendTestEmail(testRequest)
        );

        verify(emailMessageRepository, never()).save(any());
        verify(outboxEventRepository, never()).save(any());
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

    @Test
    void shouldReturnOwnedHistoryForUserWithTrimmedRecipientAndPagination() {
        authenticate("owner@example.com", "ROLE_USER");
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 30, 12, 0);
        LocalDateTime sentAt = LocalDateTime.of(2026, 12, 30, 12, 1);
        EmailMessage email = new EmailMessage();
        email.setId(55L);
        email.setRecipient("customer@example.com");
        email.setSubject("Welcome");
        email.setStatus(EmailStatus.SENT);
        email.setAttemptCount(1);
        email.setRetryCount(0);
        email.setCreatedAt(createdAt);
        email.setSentAt(sentAt);

        when(emailMessageRepository.searchEmailsForOwner(
                eq("owner@example.com"),
                eq(EmailStatus.SENT),
                eq("customer@example.com"),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(email)));

        Page<EmailHistoryResponse> result = emailService.getEmailHistory(
                EmailStatus.SENT,
                "  customer@example.com  ",
                null,
                null,
                0,
                1
        );

        assertEquals(1, result.getTotalElements());
        EmailHistoryResponse row = result.getContent().get(0);
        assertEquals(55L, row.id());
        assertEquals("customer@example.com", row.recipient());
        assertEquals("Welcome", row.subject());
        assertEquals(EmailStatus.SENT, row.status());
        assertEquals(1, row.attemptCount());
        assertEquals(0, row.retryCount());
        assertEquals(createdAt, row.createdAt());
        assertEquals(sentAt, row.sentAt());

        ArgumentCaptor<PageRequest> pageCaptor =
                ArgumentCaptor.forClass(PageRequest.class);
        verify(emailMessageRepository).searchEmailsForOwner(
                eq("owner@example.com"),
                eq(EmailStatus.SENT),
                eq("customer@example.com"),
                isNull(),
                isNull(),
                pageCaptor.capture()
        );
        assertEquals(0, pageCaptor.getValue().getPageNumber());
        assertEquals(1, pageCaptor.getValue().getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                pageCaptor.getValue().getSort().getOrderFor("createdAt").getDirection()
        );
    }

    @Test
    void shouldReturnAllHistoryForAdminWithBlankRecipientNormalizedToNull() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        LocalDateTime from = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 1, 0, 0);
        when(emailMessageRepository.searchEmails(
                isNull(),
                isNull(),
                eq(from),
                eq(to),
                any(PageRequest.class)
        )).thenReturn(Page.empty());

        Page<EmailHistoryResponse> result = emailService.getEmailHistory(
                null,
                "   ",
                from,
                to,
                0,
                100
        );

        assertTrue(result.isEmpty());
        verify(emailMessageRepository).searchEmails(
                isNull(),
                isNull(),
                eq(from),
                eq(to),
                any(PageRequest.class)
        );
    }

    @Test
    void shouldRejectInvalidPaginationAndDateRangeInGetEmailHistory() {
        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistory(null, null, null, null, -1, 20)
        );
        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistory(null, null, null, null, 0, 0)
        );
        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistory(null, null, null, null, 0, 101)
        );

        LocalDateTime from = LocalDateTime.of(2026, 12, 10, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 9, 0, 0);
        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistory(null, null, from, to, 0, 20)
        );
        verifyNoInteractions(emailMessageRepository);
    }


    @Test
    void shouldReturnFirstCursorPageForUserAndGenerateNextCursor() {
        authenticate("owner@example.com", "ROLE_USER");

        LocalDateTime createdAt =
                LocalDateTime.of(2026, 12, 30, 12, 0);

        List<EmailMessage> emails = new ArrayList<>();

        for (long id = 1; id <= 3; id++) {
            EmailMessage email = new EmailMessage();
            email.setId(id);
            email.setRecipient("customer@example.com");
            email.setSubject("Welcome " + id);
            email.setStatus(EmailStatus.SENT);
            email.setAttemptCount(1);
            email.setRetryCount(0);
            email.setCreatedAt(createdAt.minusMinutes(id));
            emails.add(email);
        }

        when(emailMessageRepository.searchEmailsForOwnerAfterCursor(
                eq("owner@example.com"),
                eq(EmailStatus.SENT),
                eq("customer@example.com"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(emails);

        EmailHistoryCursorResponse result =
                emailService.getEmailHistoryCursor(
                        EmailStatus.SENT,
                        " customer@example.com ",
                        null,
                        null,
                        null,
                        2
                );

        assertEquals(2, result.content().size());
        assertTrue(result.hasNext());
        assertNotNull(result.nextCursor());

        EmailHistoryCursor decoded =
                EmailHistoryCursor.decode(result.nextCursor());

        assertEquals(emails.get(1).getCreatedAt(), decoded.createdAt());
        assertEquals(emails.get(1).getId(), decoded.id());

        verify(emailMessageRepository).searchEmailsForOwnerAfterCursor(
                eq("owner@example.com"),
                eq(EmailStatus.SENT),
                eq("customer@example.com"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                argThat(pageable ->
                        pageable.getPageNumber() == 0
                                && pageable.getPageSize() == 3)
        );
    }

    @Test
    void shouldReturnLastCursorPageForAdminWithoutNextCursor() {
        authenticate("admin@example.com", "ROLE_ADMIN");

        EmailMessage email = new EmailMessage();
        email.setId(10L);
        email.setRecipient("customer@example.com");
        email.setSubject("Welcome");
        email.setStatus(EmailStatus.SENT);
        email.setAttemptCount(1);
        email.setRetryCount(0);
        email.setCreatedAt(
                LocalDateTime.of(2026, 12, 30, 12, 0)
        );

        when(emailMessageRepository.searchEmailsAfterCursor(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                any(PageRequest.class)
        )).thenReturn(List.of(email));

        EmailHistoryCursorResponse result =
                emailService.getEmailHistoryCursor(
                        null,
                        " ",
                        null,
                        null,
                        null,
                        20
                );

        assertEquals(1, result.content().size());
        assertFalse(result.hasNext());
        assertNull(result.nextCursor());

        verify(emailMessageRepository).searchEmailsAfterCursor(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                argThat(pageable ->
                        pageable.getPageNumber() == 0
                                && pageable.getPageSize() == 21)
        );
    }

    @Test
    void shouldUseDecodedCursorForNextUserPage() {
        authenticate("owner@example.com", "ROLE_USER");

        LocalDateTime cursorTime =
                LocalDateTime.of(2026, 12, 30, 12, 0);

        String cursor = new EmailHistoryCursor(
                cursorTime,
                50L
        ).encode();

        when(emailMessageRepository.searchEmailsForOwnerAfterCursor(
                eq("owner@example.com"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(cursorTime),
                eq(50L),
                any(PageRequest.class)
        )).thenReturn(List.of());

        EmailHistoryCursorResponse result =
                emailService.getEmailHistoryCursor(
                        null,
                        null,
                        null,
                        null,
                        cursor,
                        20
                );

        assertTrue(result.content().isEmpty());
        assertFalse(result.hasNext());
        assertNull(result.nextCursor());

        verify(emailMessageRepository).searchEmailsForOwnerAfterCursor(
                eq("owner@example.com"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(cursorTime),
                eq(50L),
                any(PageRequest.class)
        );
    }

    @Test
    void shouldRejectInvalidCursor() {
        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistoryCursor(
                        null,
                        null,
                        null,
                        null,
                        "invalid-cursor",
                        20
                )
        );

        verifyNoInteractions(emailMessageRepository);
    }

    @Test
    void shouldRejectInvalidCursorPaginationSize() {
        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistoryCursor(
                        null, null, null, null, null, 0
                )
        );

        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistoryCursor(
                        null, null, null, null, null, 101
                )
        );

        verifyNoInteractions(emailMessageRepository);
    }

    @Test
    void shouldRejectInvalidCursorDateRange() {
        LocalDateTime from =
                LocalDateTime.of(2026, 12, 10, 0, 0);

        LocalDateTime to =
                LocalDateTime.of(2026, 12, 9, 0, 0);

        assertThrows(
                InvalidInputException.class,
                () -> emailService.getEmailHistoryCursor(
                        null, null, from, to, null, 20
                )
        );

        verifyNoInteractions(emailMessageRepository);
    }

    @Test
    void shouldReturnEmailDetailsForAdminAndThrowWhenMissing() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        LocalDateTime now = LocalDateTime.of(2026, 12, 31, 9, 0);
        EmailMessage email = new EmailMessage();
        email.setId(77L);
        email.setRecipient("customer@example.com");
        email.setSubject("Subject");
        email.setTemplateId(3L);
        email.setRenderedBody("<p>Body</p>");
        email.setStatus(EmailStatus.FAILED);
        email.setAttemptCount(5);
        email.setRetryCount(5);
        email.setLastError("SMTP error");
        email.setCreatedAt(now);
        email.setUpdatedAt(now);
        email.setSentAt(null);

        when(emailMessageRepository.findById(77L)).thenReturn(Optional.of(email));
        when(emailMessageRepository.findById(999L)).thenReturn(Optional.empty());

        EmailDetailResponse details = emailService.getEmailDetails(77L);
        assertEquals(77L, details.id());
        assertEquals("customer@example.com", details.recipient());
        assertEquals("Subject", details.subject());
        assertEquals(3L, details.templateId());
        assertEquals("<p>Body</p>", details.renderedBody());
        assertEquals(EmailStatus.FAILED, details.status());
        assertEquals(5, details.attemptCount());
        assertEquals(5, details.retryCount());
        assertEquals("SMTP error", details.lastError());
        assertEquals(now, details.createdAt());
        assertEquals(now, details.updatedAt());
        assertNull(details.sentAt());

        assertThrows(
                ResourceNotFoundException.class,
                () -> emailService.getEmailDetails(999L)
        );
    }

    @Test
    void shouldThrowResourceNotFoundForUnownedEmailDetailsAsUser() {
        authenticate("user@example.com", "ROLE_USER");
        when(emailMessageRepository.findByIdAndOwnerEmail(88L, "user@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> emailService.getEmailDetails(88L)
        );
    }

    private void authenticate(String email, String role) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(email)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        jwt,
                        null,
                        List.of(new SimpleGrantedAuthority(role))
                )
        );
    }
}
