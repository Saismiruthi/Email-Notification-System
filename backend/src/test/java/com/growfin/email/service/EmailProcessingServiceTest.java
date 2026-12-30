
package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.EmailNotClaimableException;
import com.growfin.email.exception.EmailPostSendPersistenceException;
import com.growfin.email.messaging.MailProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailProcessingServiceTest {

    @Mock
    private EmailStateTransitionService stateTransitionService;

    @Mock
    private MailProvider mailProvider;

    @InjectMocks
    private EmailProcessingService emailProcessingService;

    private EmailMessage email;

    @BeforeEach
    void setUp() {
        email = new EmailMessage();
        email.setId(10L);
        email.setRecipient("customer@example.com");
        email.setSubject("Order Confirmation");
        email.setRenderedBody("<h1>Your order is confirmed</h1>");
        email.setStatus(EmailStatus.QUEUED);
        email.setAttemptCount(0);
        email.setRetryCount(0);
    }

    @Test
    void shouldSendEmailSuccessfully() {
        email.setStatus(EmailStatus.PROCESSING);
        email.setAttemptCount(1);
        when(stateTransitionService.claimForProcessing(10L))
                .thenReturn(email);
        EmailMessage sentEmail = email;
        sentEmail.setStatus(EmailStatus.SENT);
        sentEmail.setSentAt(java.time.LocalDateTime.now());
        when(stateTransitionService.markSent(10L))
                .thenReturn(sentEmail);

        emailProcessingService.processEmail(10L);

        assertEquals(EmailStatus.SENT, email.getStatus());
        assertEquals(1, email.getAttemptCount());
        assertNotNull(email.getSentAt());
        assertNull(email.getLastError());

        verify(mailProvider).send(
                "customer@example.com",
                "Order Confirmation",
                "<h1>Your order is confirmed</h1>"
        );

        verify(stateTransitionService).markSent(10L);
    }

    @Test
    void shouldMarkEmailFailedWhenProviderThrowsException() {
        email.setStatus(EmailStatus.PROCESSING);
        when(stateTransitionService.claimForProcessing(10L))
                .thenReturn(email);

        doThrow(new RuntimeException("SMTP connection failed"))
                .when(mailProvider)
                .send(anyString(), anyString(), anyString());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> emailProcessingService.processEmail(10L)
        );

        assertEquals(
                "Mail provider failed to deliver email",
                exception.getMessage()
        );

        verify(stateTransitionService, never()).markSent(10L);
    }

    @Test
    void shouldNotClassifyPostSendPersistenceFailureAsProviderFailure() {
        email.setStatus(EmailStatus.PROCESSING);
        when(stateTransitionService.claimForProcessing(10L))
                .thenReturn(email);
        when(stateTransitionService.markSent(10L))
                .thenThrow(new RuntimeException("Database unavailable"));

        assertThrows(
                EmailPostSendPersistenceException.class,
                () -> emailProcessingService.processEmail(10L)
        );

        verify(mailProvider).send(
                "customer@example.com",
                "Order Confirmation",
                "<h1>Your order is confirmed</h1>"
        );
    }

    @Test
    void shouldSkipEmailThatIsAlreadySent() {
        when(stateTransitionService.claimForProcessing(10L))
                .thenThrow(new EmailNotClaimableException("Not queued"));

        emailProcessingService.processEmail(10L);

        verifyNoInteractions(mailProvider);
        verify(stateTransitionService, never()).markSent(10L);
    }

    @Test
    void shouldThrowExceptionWhenEmailDoesNotExist() {
        when(stateTransitionService.claimForProcessing(99L))
                .thenThrow(new IllegalArgumentException("Email not found"));

        assertThrows(
                IllegalArgumentException.class,
                () -> emailProcessingService.processEmail(99L)
        );

        verifyNoInteractions(mailProvider);
        verify(stateTransitionService, never()).markSent(99L);
    }

    @Test
    void shouldPropagateUnexpectedClaimPersistenceErrors() {
        when(stateTransitionService.claimForProcessing(10L))
                .thenThrow(new RuntimeException("Database unavailable"));

        assertThrows(
                RuntimeException.class,
                () -> emailProcessingService.processEmail(10L)
        );

        verifyNoInteractions(mailProvider);
    }
}
