
package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.messaging.MailProvider;
import com.growfin.email.repository.EmailMessageRepository;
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
    private EmailMessageRepository emailMessageRepository;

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
        when(emailMessageRepository.claimEmailForProcessing(10L))
                .thenAnswer(invocation -> {
                    email.setStatus(EmailStatus.PROCESSING);
                    email.setAttemptCount(email.getAttemptCount() + 1);
                    return 1;
                });

        when(emailMessageRepository.findById(10L))
                .thenReturn(Optional.of(email));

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

        verify(emailMessageRepository, times(1)).save(email);
    }

    @Test
    void shouldMarkEmailFailedWhenProviderThrowsException() {
        when(emailMessageRepository.claimEmailForProcessing(10L))
                .thenAnswer(invocation -> {
                    email.setStatus(EmailStatus.PROCESSING);
                    email.setAttemptCount(email.getAttemptCount() + 1);
                    return 1;
                });

        when(emailMessageRepository.findById(10L))
                .thenReturn(Optional.of(email));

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

        assertEquals(EmailStatus.FAILED, email.getStatus());
        assertEquals(1, email.getAttemptCount());
        assertEquals("SMTP connection failed", email.getLastError());

        verify(emailMessageRepository, times(1)).save(email);
    }

    @Test
    void shouldSkipEmailThatIsAlreadySent() {
        when(emailMessageRepository.claimEmailForProcessing(10L))
                .thenReturn(0);

        when(emailMessageRepository.existsById(10L))
                .thenReturn(true);

        emailProcessingService.processEmail(10L);

        verifyNoInteractions(mailProvider);
        verify(emailMessageRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenEmailDoesNotExist() {
        when(emailMessageRepository.claimEmailForProcessing(99L))
                .thenReturn(0);

        when(emailMessageRepository.existsById(99L))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> emailProcessingService.processEmail(99L)
        );

        verifyNoInteractions(mailProvider);
        verify(emailMessageRepository, never()).save(any());
    }
}
