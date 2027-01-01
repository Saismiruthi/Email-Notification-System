
package com.growfin.email.service;

import com.growfin.email.dto.DeadLetterResponse;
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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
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

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRecordNewDeadLetterWithDefaultReplayCountZero() {
        EmailEvent event = new EmailEvent(101L, "EMAIL_SEND", 6);
        when(deadLetterRepository.findByEmailMessageId(101L))
                .thenReturn(Optional.empty());

        deadLetterService.recordDeadLetter(event, "SMTP exhausted");

        ArgumentCaptor<DeadLetterMessage> captor =
                ArgumentCaptor.forClass(DeadLetterMessage.class);
        verify(deadLetterRepository).save(captor.capture());
        DeadLetterMessage saved = captor.getValue();
        assertEquals(101L, saved.getEmailMessageId());
        assertEquals("EMAIL_SEND", saved.getEventType());
        assertEquals("PENDING", saved.getStatus());
        assertEquals("SMTP exhausted", saved.getFailureReason());
        assertEquals(0, saved.getReplayCount());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void shouldUpdateExistingDeadLetterWhilePreservingReplayCount() {
        EmailEvent event = new EmailEvent(101L, "EMAIL_SEND", 6);
        DeadLetterMessage existing = new DeadLetterMessage();
        existing.setId(5L);
        existing.setEmailMessageId(101L);
        existing.setReplayCount(2);
        when(deadLetterRepository.findByEmailMessageId(101L))
                .thenReturn(Optional.of(existing));

        deadLetterService.recordDeadLetter(event, "Second failure");

        verify(deadLetterRepository).save(existing);
        assertEquals("PENDING", existing.getStatus());
        assertEquals("Second failure", existing.getFailureReason());
        assertEquals(2, existing.getReplayCount());
    }

    @Test
    void shouldReturnAllDeadLettersOrdered() {
        DeadLetterMessage msg = new DeadLetterMessage();
        msg.setId(1L);
        msg.setEmailMessageId(101L);
        msg.setEventType("EMAIL_SEND");
        msg.setStatus("PENDING");
        msg.setFailureReason("SMTP failed");
        msg.setReplayCount(0);
        msg.setCreatedAt(LocalDateTime.now());
        when(deadLetterRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(msg));

        List<DeadLetterResponse> responses = deadLetterService.getAllDeadLetters();

        assertEquals(1, responses.size());
        assertEquals(1L, responses.get(0).id());
        assertEquals(101L, responses.get(0).emailMessageId());
        assertEquals("PENDING", responses.get(0).status());
    }

    @Test
    void shouldReturnDeadLetterByIdAndThrowWhenMissing() {
        DeadLetterMessage msg = new DeadLetterMessage();
        msg.setId(1L);
        msg.setEmailMessageId(101L);
        msg.setEventType("EMAIL_SEND");
        msg.setStatus("PENDING");
        when(deadLetterRepository.findById(1L))
                .thenReturn(Optional.of(msg));
        when(deadLetterRepository.findById(999L))
                .thenReturn(Optional.empty());

        DeadLetterResponse found = deadLetterService.getDeadLetterById(1L);
        assertEquals(1L, found.id());
        assertEquals(101L, found.emailMessageId());

        assertThrows(
                ResourceNotFoundException.class,
                () -> deadLetterService.getDeadLetterById(999L)
        );
    }

    @Test
    void shouldReplayDeadLetterSuccessfully() throws Exception {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("admin@example.com")
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        jwt,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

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
        email.setLastError("Old SMTP error");

        when(deadLetterRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(deadLetter));

        when(emailRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.of(email));

        when(objectMapper.writeValueAsString(any(EmailEvent.class)))
                .thenReturn("{\"emailMessageId\":101,\"retryCount\":5}");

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
        assertEquals("admin@example.com", response.replayRequestedBy());
        assertNotNull(response.replayRequestedAt());
        assertNotNull(response.lastReplayedAt());

        assertEquals(EmailStatus.QUEUED, email.getStatus());
        assertEquals(5, email.getRetryCount());
        assertNull(email.getLastError());

        ArgumentCaptor<OutboxEvent> outboxCaptor =
                ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        OutboxEvent outbox = outboxCaptor.getValue();
        assertEquals("EMAIL_SEND", outbox.getEventType());
        assertEquals("{\"emailMessageId\":101,\"retryCount\":5}", outbox.getPayload());
        assertEquals("PENDING", outbox.getStatus());
        assertEquals(0, outbox.getPublishAttempts());

        verify(deadLetterRepository).save(deadLetter);
        verify(emailRepository).save(email);
        verify(replayAuditService).recordSuccess(
                eq(1L),
                eq(101L),
                eq("admin@example.com"),
                any(LocalDateTime.class),
                eq(77L)
        );
    }

    @Test
    void shouldReplayWithNonJwtAuthenticationActor() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "operator-principal",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        DeadLetterMessage deadLetter = new DeadLetterMessage();
        deadLetter.setId(2L);
        deadLetter.setEmailMessageId(102L);
        deadLetter.setStatus("PENDING");
        deadLetter.setReplayCount(0);

        EmailMessage email = new EmailMessage();
        email.setId(102L);
        email.setStatus(EmailStatus.FAILED);
        email.setRetryCount(6);

        when(deadLetterRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(deadLetter));
        when(emailRepository.findByIdForUpdate(102L))
                .thenReturn(Optional.of(email));
        when(objectMapper.writeValueAsString(any(EmailEvent.class)))
                .thenReturn("{}");
        when(outboxRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> {
                    OutboxEvent e = invocation.getArgument(0);
                    e.setId(80L);
                    return e;
                });

        var response = deadLetterService.replayDeadLetter(2L);
        assertEquals("operator-principal", response.replayRequestedBy());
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

        verify(replayAuditService).recordFailure(
                eq(1L),
                eq(101L),
                isNull(),
                any(LocalDateTime.class),
                eq("Dead letter is not pending"),
                isNull()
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

        verify(replayAuditService).recordFailure(
                eq(1L),
                eq(101L),
                isNull(),
                any(LocalDateTime.class),
                eq("Only failed emails can be replayed"),
                isNull()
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
