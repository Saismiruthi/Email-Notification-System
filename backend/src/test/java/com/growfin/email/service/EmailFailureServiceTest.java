
package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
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
class EmailFailureServiceTest {

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @InjectMocks
    private EmailFailureService emailFailureService;

    private EmailMessage email;

    @BeforeEach
    void setUp() {
        email = new EmailMessage();
        email.setId(10L);
        email.setStatus(EmailStatus.FAILED);
        email.setAttemptCount(1);
        email.setRetryCount(0);
    }

    @Test
    void shouldRecordFailureAndIncrementCounters() {
        when(emailMessageRepository.findById(10L))
                .thenReturn(Optional.of(email));

        int retryCount = emailFailureService.recordFailure(
                10L,
                "SMTP connection failed"
        );

        assertEquals(1, retryCount);
        assertEquals(1, email.getAttemptCount());
        assertEquals(1, email.getRetryCount());
        assertEquals(EmailStatus.QUEUED, email.getStatus());
        assertEquals("SMTP connection failed", email.getLastError());

        verify(emailMessageRepository).save(email);
    }

    @Test
    void shouldIncrementRetryCountOnRepeatedFailure() {
        email.setAttemptCount(2);
        email.setRetryCount(2);

        when(emailMessageRepository.findById(10L))
                .thenReturn(Optional.of(email));

        int retryCount = emailFailureService.recordFailure(
                10L,
                "SMTP unavailable"
        );

        assertEquals(3, retryCount);
        assertEquals(2, email.getAttemptCount());
        assertEquals(3, email.getRetryCount());
    }

    @Test
    void shouldThrowExceptionWhenEmailDoesNotExist() {
        when(emailMessageRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> emailFailureService.recordFailure(
                        99L,
                        "SMTP failed"
                )
        );

        verify(emailMessageRepository, never()).save(any());
    }
}
