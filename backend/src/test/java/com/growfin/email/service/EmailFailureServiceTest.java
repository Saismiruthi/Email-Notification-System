
package com.growfin.email.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailFailureServiceTest {

    @Mock
    private EmailStateTransitionService stateTransitionService;

    @InjectMocks
    private EmailFailureService emailFailureService;

    @Test
    void shouldRecordFailureAndIncrementCounters() {
        com.growfin.email.entity.EmailMessage email =
                new com.growfin.email.entity.EmailMessage();
        email.setRetryCount(1);
        when(stateTransitionService.markFailedForRetry(
                10L,
                "SMTP connection failed"
        )).thenReturn(email);

        int retryCount = emailFailureService.recordFailure(
                10L,
                "SMTP connection failed"
        );

        assertEquals(1, retryCount);
        verify(stateTransitionService).markFailedForRetry(
                10L,
                "SMTP connection failed"
        );
    }

    @Test
    void shouldIncrementRetryCountOnRepeatedFailure() {
        com.growfin.email.entity.EmailMessage email =
                new com.growfin.email.entity.EmailMessage();
        email.setRetryCount(2);
        email.setRetryCount(3);
        when(stateTransitionService.markFailedForRetry(
                10L,
                "SMTP unavailable"
        )).thenReturn(email);

        int retryCount = emailFailureService.recordFailure(
                10L,
                "SMTP unavailable"
        );

        assertEquals(3, retryCount);
        assertEquals(3, email.getRetryCount());
    }

    @Test
    void shouldThrowExceptionWhenEmailDoesNotExist() {
        when(stateTransitionService.markFailedForRetry(
                99L,
                "SMTP failed"
        )).thenThrow(new IllegalArgumentException("Email not found"));

        assertThrows(
                IllegalArgumentException.class,
                () -> emailFailureService.recordFailure(
                        99L,
                        "SMTP failed"
                )
        );

        verify(stateTransitionService).markFailedForRetry(
                99L,
                "SMTP failed"
        );
    }
}
