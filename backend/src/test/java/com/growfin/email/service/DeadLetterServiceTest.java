
package com.growfin.email.service;

import com.growfin.email.entity.DeadLetterMessage;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.messaging.EmailEvent;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.repository.DeadLetterMessageRepository;
import com.growfin.email.repository.EmailMessageRepository;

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

    private DeadLetterService deadLetterService;

    @BeforeEach
    void setUp() {
        deadLetterRepository = mock(DeadLetterMessageRepository.class);
        emailRepository = mock(EmailMessageRepository.class);
        outboxRepository = mock(OutboxEventRepository.class);
        objectMapper = mock(ObjectMapper.class);

        deadLetterService = new DeadLetterService(
                deadLetterRepository,
                emailRepository,
                outboxRepository,
                objectMapper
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

        when(emailRepository.findById(101L))
                .thenReturn(Optional.of(email));

        when(objectMapper.writeValueAsString(any(EmailEvent.class)))
                .thenReturn("{\"emailMessageId\":101}");

        when(outboxRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = deadLetterService.replayDeadLetter(1L);

        assertEquals("REPLAYED", response.status());
        assertEquals(1, response.replayCount());

        assertEquals(EmailStatus.QUEUED, email.getStatus());
        assertEquals(0, email.getRetryCount());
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
                IllegalStateException.class,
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

        when(emailRepository.findById(101L))
                .thenReturn(Optional.of(email));

        assertThrows(
                IllegalStateException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verifyNoInteractions(outboxRepository);
    }

    @Test
    void shouldThrowExceptionForUnknownDeadLetter() {

        when(deadLetterRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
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

        when(emailRepository.findById(101L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> deadLetterService.replayDeadLetter(1L)
        );

        verifyNoInteractions(outboxRepository);
    }
}
