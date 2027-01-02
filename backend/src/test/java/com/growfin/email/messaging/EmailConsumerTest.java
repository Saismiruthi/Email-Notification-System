package com.growfin.email.messaging;

import com.growfin.email.exception.EmailPostSendPersistenceException;
import com.growfin.email.service.EmailFailureService;
import com.growfin.email.service.EmailProcessingService;
import com.growfin.email.service.EmailRetryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailConsumerTest {

    @Mock
    private EmailProcessingService emailProcessingService;

    @Mock
    private EmailFailureService emailFailureService;

    @Mock
    private EmailRetryService emailRetryService;

    @InjectMocks
    private EmailConsumer emailConsumer;

    @Test
    void shouldProcessEmailSuccessfullyWithoutInvokingFailureOrRetry() {
        EmailEvent event = new EmailEvent(42L, "EMAIL_SEND", 0);

        emailConsumer.consume(event);

        verify(emailProcessingService).processEmail(42L);
        verifyNoInteractions(emailFailureService, emailRetryService);
    }

    @Test
    void shouldNotRetryWhenPostSendPersistenceFails() {
        EmailEvent event = new EmailEvent(42L, "EMAIL_SEND", 0);
        doThrow(new EmailPostSendPersistenceException(
                "DB update failed",
                new RuntimeException("Connection lost")
        )).when(emailProcessingService).processEmail(42L);

        emailConsumer.consume(event);

        verify(emailProcessingService).processEmail(42L);
        verifyNoInteractions(emailFailureService, emailRetryService);
    }

    @Test
    void shouldRecordFailureAndScheduleRetryWhenProcessingFails() {
        EmailEvent event = new EmailEvent(42L, "EMAIL_SEND", 1);
        doThrow(new IllegalStateException("SMTP timeout"))
                .when(emailProcessingService).processEmail(42L);
        when(emailFailureService.recordFailure(42L, "SMTP timeout"))
                .thenReturn(2);

        emailConsumer.consume(event);

        verify(emailFailureService).recordFailure(42L, "SMTP timeout");

        ArgumentCaptor<EmailEvent> retryCaptor =
                ArgumentCaptor.forClass(EmailEvent.class);
        verify(emailRetryService).handleFailure(retryCaptor.capture());

        EmailEvent retryEvent = retryCaptor.getValue();
        assertEquals(42L, retryEvent.emailMessageId());
        assertEquals("EMAIL_SEND", retryEvent.eventType());
        assertEquals(2, retryEvent.retryCount());
    }
}
