package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.entity.EmailTransitionAudit;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTransitionAuditRepository;
import com.growfin.email.repository.UserRepository;
import com.growfin.email.entity.User;
import com.growfin.email.exception.EmailNotClaimableException;
import com.growfin.email.exception.ForbiddenOperationException;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import jakarta.persistence.Column;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailStateTransitionServiceTest {

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @Mock
    private EmailTransitionAuditRepository auditRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private EmailStateTransitionService transitionService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldClaimQueuedEmailForProcessingAndCreateAudit() {
        authenticate("worker@example.com", "ROLE_ADMIN");
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        email.setAttemptCount(1);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(emailMessageRepository.save(email)).thenReturn(email);

        EmailMessage result = transitionService.claimForProcessing(10L);

        assertEquals(EmailStatus.PROCESSING, result.getStatus());
        assertEquals(2, result.getAttemptCount());

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        EmailTransitionAudit audit = auditCaptor.getValue();
        assertEquals(10L, audit.getEmailId());
        assertEquals(EmailStatus.QUEUED, audit.getPreviousStatus());
        assertEquals(EmailStatus.PROCESSING, audit.getNewStatus());
        assertEquals("PROCESS", audit.getOperationType());
        assertEquals("Worker claimed email", audit.getReason());
        assertEquals("worker@example.com", audit.getActorEmail());
        assertEquals(1L, audit.getActorUserId());
    }

    @Test
    void shouldRejectClaimWhenEmailIsNotQueued() {
        EmailMessage email = email(10L, EmailStatus.SENT);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                EmailNotClaimableException.class,
                () -> transitionService.claimForProcessing(10L)
        );
        verify(auditRepository, never()).save(any());
    }

    @Test
    void shouldThrowResourceNotFoundWhenClaimingMissingEmail() {
        when(emailMessageRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> transitionService.claimForProcessing(999L)
        );
    }

    @Test
    void shouldMarkProcessingEmailAsSentAndClearLastError() {
        EmailMessage email = email(10L, EmailStatus.PROCESSING);
        email.setLastError("previous transient error");
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(emailMessageRepository.save(email)).thenReturn(email);

        EmailMessage result = transitionService.markSent(10L);

        assertEquals(EmailStatus.SENT, result.getStatus());
        assertNotNull(result.getSentAt());
        assertNull(result.getLastError());

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        EmailTransitionAudit audit = auditCaptor.getValue();
        assertEquals(EmailStatus.PROCESSING, audit.getPreviousStatus());
        assertEquals(EmailStatus.SENT, audit.getNewStatus());
        assertEquals("DELIVER", audit.getOperationType());
    }

    @Test
    void shouldRejectMarkSentWhenNotProcessing() {
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                InvalidStateException.class,
                () -> transitionService.markSent(10L)
        );
    }

    @Test
    void shouldMarkProcessingEmailFailedForRetryAndIncrementRetryCount() {
        EmailMessage email = email(10L, EmailStatus.PROCESSING);
        email.setRetryCount(1);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(emailMessageRepository.save(email)).thenReturn(email);

        EmailMessage result =
                transitionService.markFailedForRetry(10L, "SMTP timeout");

        assertEquals(EmailStatus.QUEUED, result.getStatus());
        assertEquals("SMTP timeout", result.getLastError());
        assertNotNull(result.getFailedAt());
        assertEquals(2, result.getRetryCount());

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository, times(2)).save(auditCaptor.capture());
        List<EmailTransitionAudit> audits = auditCaptor.getAllValues();
        assertEquals(EmailStatus.FAILED, audits.get(0).getNewStatus());
        assertEquals("PROVIDER_FAILURE", audits.get(0).getOperationType());
        assertEquals("SMTP timeout", audits.get(0).getReason());
        assertEquals(EmailStatus.QUEUED, audits.get(1).getNewStatus());
        assertEquals("RETRY_SCHEDULE", audits.get(1).getOperationType());
    }

    @Test
    void shouldMarkQueuedEmailPermanentlyFailed() {
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(emailMessageRepository.save(email)).thenReturn(email);

        EmailMessage result = transitionService.markPermanentlyFailed(
                10L,
                "Maximum retry attempts exceeded"
        );

        assertEquals(EmailStatus.FAILED, result.getStatus());
        assertEquals("Maximum retry attempts exceeded", result.getLastError());
        assertNotNull(result.getFailedAt());

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertEquals("PERMANENT_FAILURE", auditCaptor.getValue().getOperationType());
    }

    @Test
    void shouldCancelQueuedEmailAndCreateAudit() {
        authenticate("operator@example.com", "ROLE_ADMIN");
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        var response = transitionService.cancel(10L, "No longer needed");

        assertEquals(10L, response.emailId());
        assertEquals(EmailStatus.CANCELLED, response.status());
        assertEquals("CANCEL", response.operation());
        assertEquals(EmailStatus.CANCELLED, email.getStatus());
        assertNotNull(email.getCancelledAt());
        assertEquals("operator@example.com", email.getCancelledBy());

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        EmailTransitionAudit audit = auditCaptor.getValue();
        assertEquals(10L, audit.getEmailId());
        assertEquals(EmailStatus.QUEUED, audit.getPreviousStatus());
        assertEquals(EmailStatus.CANCELLED, audit.getNewStatus());
        assertEquals("CANCEL", audit.getOperationType());
        assertEquals("No longer needed", audit.getReason());
        assertEquals("operator@example.com", audit.getActorEmail());
        assertEquals(1L, audit.getActorUserId());
    }

    @Test
    void shouldUseDefaultReasonWhenCancelReasonIsBlankAndHandleNonJwtActor() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "operator-name",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );
        when(userRepository.findByEmail("operator-name"))
                .thenReturn(Optional.empty());
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        transitionService.cancel(10L, "   ");

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertEquals("Cancelled by operator", auditCaptor.getValue().getReason());
        assertEquals("operator-name", auditCaptor.getValue().getActorEmail());
        assertNull(auditCaptor.getValue().getActorUserId());
        assertEquals("operator-name", email.getCancelledBy());
    }

    @Test
    void shouldRejectCancellationAfterProcessingStarted() {
        EmailMessage email = email(10L, EmailStatus.PROCESSING);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                InvalidStateException.class,
                () -> transitionService.cancel(10L, "Too late")
        );
        verify(auditRepository, never()).save(any());
    }

    @Test
    void shouldRetryFailedEmailAndCreateAudit() throws Exception {
        authenticate("admin@example.com", "ROLE_ADMIN");
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setRetryCount(2);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":10,\"retryCount\":3}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = transitionService.retry(10L, "Manual retry");

        assertEquals(10L, response.emailId());
        assertEquals(EmailStatus.QUEUED, response.status());
        assertEquals("RETRY", response.operation());
        assertEquals(3, email.getRetryCount());

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertEquals(EmailStatus.FAILED, auditCaptor.getValue().getPreviousStatus());
        assertEquals(EmailStatus.QUEUED, auditCaptor.getValue().getNewStatus());
        assertEquals("RETRY", auditCaptor.getValue().getOperationType());
        assertEquals("Manual retry", auditCaptor.getValue().getReason());

        ArgumentCaptor<OutboxEvent> outboxCaptor =
                ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent outbox = outboxCaptor.getValue();
        assertEquals("EMAIL_SEND", outbox.getEventType());
        assertEquals("{\"emailMessageId\":10,\"retryCount\":3}", outbox.getPayload());
        assertEquals("PENDING", outbox.getStatus());
        assertEquals(0, outbox.getPublishAttempts());
    }

    @Test
    void shouldUseDefaultReasonAndRejectSerializationFailureDuringManualRetry() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "   ",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setRetryCount(0);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any()))
                .thenThrow(new RuntimeException("JSON error"));

        assertThrows(
                InvalidStateException.class,
                () -> transitionService.retry(10L, null)
        );

        ArgumentCaptor<EmailTransitionAudit> auditCaptor =
                ArgumentCaptor.forClass(EmailTransitionAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertEquals("Manual retry requested", auditCaptor.getValue().getReason());
        assertNull(auditCaptor.getValue().getActorEmail());
    }

    @Test
    void shouldRejectNonOwnerRetryForUserRole() {
        authenticate("other@example.com", "ROLE_USER");
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setOwnerEmail("owner@example.com");
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                ForbiddenOperationException.class,
                () -> transitionService.retry(10L, "Retry")
        );
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void shouldPublishPersistedRetryCountDuringManualRetry() throws Exception {
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setRetryCount(4);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":10}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        transitionService.retry(10L, "Manual retry");

        verify(objectMapper).writeValueAsString(
                argThat(event ->
                        event instanceof com.growfin.email.messaging.EmailEvent
                                && ((com.growfin.email.messaging.EmailEvent) event)
                                .retryCount() == 5)
        );
    }

    @Test
    void shouldRejectManualRetryAtConfiguredLimit() {
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setRetryCount(EmailStateTransitionService.MAX_RETRIES);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                InvalidStateException.class,
                () -> transitionService.retry(10L, "Too late")
        );
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void shouldAllowOwnerToCancelOwnedEmail() {
        authenticate("owner@example.com", "ROLE_USER");
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        email.setOwnerEmail("owner@example.com");
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        var response = transitionService.cancel(10L, "Owner cancellation");

        assertEquals(EmailStatus.CANCELLED, response.status());
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldHideAndRejectNonOwnerCancellation() {
        authenticate("other@example.com", "ROLE_USER");
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        email.setOwnerEmail("owner@example.com");
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                ForbiddenOperationException.class,
                () -> transitionService.cancel(10L, "Not mine")
        );
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAllowAdminToCancelAnyEmail() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        email.setOwnerEmail("owner@example.com");
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        var response = transitionService.cancel(10L, "Admin cancellation");

        assertEquals(EmailStatus.CANCELLED, response.status());
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAllowSupportToRetryAnyFailedEmail() throws Exception {
        authenticate("support@example.com", "ROLE_SUPPORT");
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setOwnerEmail("owner@example.com");
        email.setRetryCount(1);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = transitionService.retry(10L, "Support retry");

        assertEquals(EmailStatus.QUEUED, response.status());
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectRetryOfSentEmail() {
        EmailMessage email = email(10L, EmailStatus.SENT);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        assertThrows(
                InvalidStateException.class,
                () -> transitionService.retry(10L, "Duplicate")
        );
    }

    @Test
    void shouldUseNativeRowLockForConcurrentCancellationAndRetry()
            throws Exception {

        EmailMessage email = email(10L, EmailStatus.QUEUED);

        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        transitionService.cancel(10L, "Cancelled");

        verify(emailMessageRepository).findByIdForUpdate(10L);

        org.springframework.data.jpa.repository.Query query =
                EmailMessageRepository.class
                        .getMethod("findByIdForUpdate", Long.class)
                        .getAnnotation(
                                org.springframework.data.jpa.repository.Query.class
                        );

        assertNotNull(query);
        assertTrue(query.nativeQuery());
        assertTrue(query.value().contains("FOR UPDATE"));
        assertTrue(query.value().contains("email_messages"));
    }

    @Test
    void sentEmailContentFieldsShouldBeNonUpdatable() throws Exception {
        assertFalse(field("recipient").updatable());
        assertFalse(field("subject").updatable());
        assertFalse(field("renderedBody").updatable());
        assertFalse(field("sentAt").updatable());
    }

    private EmailMessage email(Long id, EmailStatus status) {
        EmailMessage email = new EmailMessage();
        email.setId(id);
        email.setStatus(status);
        email.setRetryCount(0);
        email.setAttemptCount(0);
        return email;
    }

    private Column field(String name) throws Exception {
        Field field = EmailMessage.class.getDeclaredField(name);
        return field.getAnnotation(Column.class);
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
        lenient().when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user(email)));
    }

    private User user(String email) {
        User user = new User();
        user.setId(1L);
        user.setEmail(email);
        user.setRole(email.contains("admin") ? "ADMIN"
                : email.contains("support") ? "SUPPORT" : "USER");
        return user;
    }
}
