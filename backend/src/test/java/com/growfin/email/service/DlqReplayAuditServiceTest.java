package com.growfin.email.service;

import com.growfin.email.entity.DlqReplayAudit;
import com.growfin.email.repository.DlqReplayAuditRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DlqReplayAuditServiceTest {

    @Mock
    private DlqReplayAuditRepository replayAuditRepository;

    @InjectMocks
    private DlqReplayAuditService replayAuditService;

    @Test
    void shouldPersistFailedReplayAuditWithAllFields() {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 31, 10, 15);

        replayAuditService.recordFailure(
                12L,
                205L,
                "admin@example.com",
                requestedAt,
                "Dead letter is not pending",
                88L
        );

        ArgumentCaptor<DlqReplayAudit> captor =
                ArgumentCaptor.forClass(DlqReplayAudit.class);
        verify(replayAuditRepository).save(captor.capture());

        DlqReplayAudit saved = captor.getValue();
        assertEquals(12L, saved.getDeadLetterId());
        assertEquals(205L, saved.getEmailId());
        assertEquals("admin@example.com", saved.getRequestedBy());
        assertEquals(requestedAt, saved.getRequestedAt());
        assertEquals("FAILED", saved.getOutcome());
        assertEquals("Dead letter is not pending", saved.getFailureReason());
        assertEquals(88L, saved.getOutboxEventId());
    }

    @Test
    void shouldPersistSuccessfulReplayAuditWithNullFailureReason() {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 31, 11, 30);

        replayAuditService.recordSuccess(
                15L,
                301L,
                "admin@example.com",
                requestedAt,
                99L
        );

        ArgumentCaptor<DlqReplayAudit> captor =
                ArgumentCaptor.forClass(DlqReplayAudit.class);
        verify(replayAuditRepository).save(captor.capture());

        DlqReplayAudit saved = captor.getValue();
        assertEquals(15L, saved.getDeadLetterId());
        assertEquals(301L, saved.getEmailId());
        assertEquals("admin@example.com", saved.getRequestedBy());
        assertEquals(requestedAt, saved.getRequestedAt());
        assertEquals("SUCCESS", saved.getOutcome());
        assertNull(saved.getFailureReason());
        assertEquals(99L, saved.getOutboxEventId());
    }
}
