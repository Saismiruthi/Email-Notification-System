
package com.growfin.email.service;

import com.growfin.email.entity.DeadLetterMessage;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.messaging.EmailEvent;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.DeadLetterMessageRepository;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DeadLetterServiceTest {

    private DeadLetterMessageRepository deadLetterRepository;
    private EmailMessageRepository emailRepository;
    private OutboxEventRepository outboxRepository;
    private ObjectMapper objectMapper;
    private EmailStateTransitionService stateTransitionService;
    private DlqReplayAuditService replayAuditService;

    private DeadLetterService deadLetterService;

    @BeforeEach
    void setUp() {
        deadLetterRepository = mock(DeadLetterMessageRepository.class);
        emailRepository = mock(EmailMessageRepository.class);
        outboxRepository = mock(OutboxEventRepository.class);
        objectMapper = mock(ObjectMapper.class);
        stateTransitionService = mock(EmailStateTransitionService.class);
        replayAuditService = mock(DlqReplayAuditService.class);

        deadLetterService = new DeadLetterService(
                deadLetterRepository,
                emailRepository,
                outboxRepository,
                objectMapper,
                stateTransitionService,
                replayAuditService
        );
    }

    @Test
    void shouldReplayDeadLetterSuccessfully() throws Exception {

        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(1L);
        deadLetter.setEmailMessageId(101L);
        deadLetter.setEventType("EMAIL_SEND");
        deadLetter.setStatus("PENDING");
        deadLetter.setReplayCount(0);

        EmailMessage email = new EmailMessage();
        email.setId(101L);
        email.setStatus(EmailStatus.FAILED);
        email.setRetryCount(5);

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));

        when(emailRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.of(email));

        when(objectMapper.writeValueAsString(any(EmailEvent.class)))
                .thenReturn("{\"emailMessageId\":101}");

        when(outboxRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> {
                    OutboxEvent event = invocation.getArgument(0);
                    event.setId(77L);
                    return event;
                });

        var response = deadLetterService.replayDeadLetter(1L);

        assertEquals("REPLAYED", response.status());
        assertEquals(1, response.replayCount());
        assertEquals("SUCCESS", response.replayOutcome());
        assertEquals(77L, response.replayOutboxEventId());

        assertEquals(EmailStatus.QUEUED, email.getStatus());
        assertEquals(5, email.getRetryCount());
        assertNull(email.getLastError());

        verify(outboxRepository).save(any(OutboxEvent.class));
        verify(deadLetterRepository).save(deadLetter);
        verify(emailRepository).save(email);
    }

    @Test
    void shouldRejectAlreadyReplayedDeadLetter() {

        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(1L);
        deadLetter.setEmailMessageId(101L);
        deadLetter.setStatus("REPLAYED");

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));

        assertThrows(
                InvalidStateException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verifyNoInteractions(outboxRepository);
    }

    @Test
    void shouldRejectReplayForSuccessfullySentEmail() {

        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(1L);
        deadLetter.setEmailMessageId(101L);
        deadLetter.setStatus("PENDING");
        deadLetter.setReplayCount(0);

        EmailMessage email = new EmailMessage();
        email.setId(101L);
        email.setStatus(EmailStatus.SENT);

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));

        when(emailRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.of(email));

        assertThrows(
                InvalidStateException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verifyNoInteractions(outboxRepository);
    }

    @Test
    void shouldThrowExceptionForUnknownDeadLetter() {

        when(deadLetterRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> deadLetterService.replayDeadLetter(999L)
        );

        verifyNoInteractions(outboxRepository);
    }

    @Test
    void shouldThrowExceptionWhenOriginalEmailIsMissing() {

        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(1L);
        deadLetter.setEmailMessageId(101L);
        deadLetter.setStatus("PENDING");
        deadLetter.setReplayCount(0);

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));

        when(emailRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verifyNoInteractions(outboxRepository);
    }

    @Test
    void shouldRejectReplayWhenEmailIsProcessing() {
        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(1L);
        deadLetter.setEmailMessageId(101L);
        deadLetter.setStatus("PENDING");

        EmailMessage email = new EmailMessage();
        email.setId(101L);
        email.setStatus(EmailStatus.PROCESSING);

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));
        when(emailRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.of(email));

        assertThrows(
                InvalidStateException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verifyNoInteractions(outboxRepository);
    }

    @Test
    void shouldRecordFailedReplayAuditWhenOutboxCreationFails()
            throws Exception {
        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(1L);
        deadLetter.setEmailMessageId(101L);
        deadLetter.setStatus("PENDING");

        EmailMessage email = new EmailMessage();
        email.setId(101L);
        email.setStatus(EmailStatus.FAILED);

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));
        when(emailRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any(EmailEvent.class)))
                .thenThrow(new IllegalStateException("serialization failed"));

        assertThrows(
                IllegalStateException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verify(replayAuditService).recordFailure(
                eq(1L),
                eq(101L),
                isNull(),
                any(),
                contains("serialization failed"),
                isNull()
        );
        verify(emailRepository, never()).save(any());
    }

    @Test
    void shouldCentralizePermanentFailureTransition() {
        deadLetterService.markEmailPermanentlyFailed(
                101L,
                "Maximum retry attempts exceeded"
        );

        verify(stateTransitionService).markPermanentlyFailed(
                101L,
                "Maximum retry attempts exceeded"
        );
    }
}
