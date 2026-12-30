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
import com.growfin.email.exception.ForbiddenOperationException;
import com.growfin.email.exception.InvalidStateException;
import jakarta.persistence.Column;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    @Test
    void shouldCancelQueuedEmailAndCreateAudit() {
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        var response = transitionService.cancel(10L, "No longer needed");

        assertEquals(EmailStatus.CANCELLED, response.status());
        assertEquals(EmailStatus.CANCELLED, email.getStatus());
        assertNotNull(email.getCancelledAt());
        verify(auditRepository).save(any(EmailTransitionAudit.class));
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
        EmailMessage email = email(10L, EmailStatus.FAILED);
        email.setRetryCount(2);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"emailMessageId\":10}");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = transitionService.retry(10L, "Manual retry");

        assertEquals(EmailStatus.QUEUED, response.status());
        assertEquals(3, email.getRetryCount());
        verify(auditRepository).save(any(EmailTransitionAudit.class));
        verify(outboxEventRepository).save(any(OutboxEvent.class));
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
    void shouldUsePessimisticLookupForConcurrentCancellationAndRetry()
            throws Exception {
        EmailMessage email = email(10L, EmailStatus.QUEUED);
        when(emailMessageRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(email));

        transitionService.cancel(10L, "Cancelled");

        verify(emailMessageRepository).findByIdForUpdate(10L);
        assertNotNull(EmailMessageRepository.class
                .getMethod("findByIdForUpdate", Long.class)
                .getAnnotation(org.springframework.data.jpa.repository.Lock.class));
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
        user.setEmail(email);
        user.setRole(email.contains("admin") ? "ADMIN"
                : email.contains("support") ? "SUPPORT" : "USER");
        return user;
    }
}
