
package com.growfin.email.outbox;

import com.growfin.email.config.RabbitMQConfig;
import com.growfin.email.messaging.EmailEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxPublisher outboxPublisher;

    private OutboxEvent outboxEvent;
    private EmailEvent emailEvent;

    @BeforeEach
    void setUp() {
        outboxEvent = new OutboxEvent();
        outboxEvent.setId(1L);
        outboxEvent.setEventType("EMAIL_SEND");
        outboxEvent.setPayload(
                "{\"emailMessageId\":10,\"eventType\":\"EMAIL_SEND\",\"retryCount\":0}"
        );
        outboxEvent.setStatus("PENDING");
        outboxEvent.setPublishAttempts(0);

        emailEvent = new EmailEvent(10L, "EMAIL_SEND", 0);
    }

    private void acknowledgeRabbitMessage() {
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(true, null)
            );

            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(EmailEvent.class),
                any(CorrelationData.class)
        );
    }

    @Test
    void shouldPublishPendingEventSuccessfully() throws Exception {
        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc("PENDING"))
                .thenReturn(List.of(outboxEvent));

        when(objectMapper.readValue(
                outboxEvent.getPayload(),
                EmailEvent.class
        )).thenReturn(emailEvent);

        acknowledgeRabbitMessage();

        outboxPublisher.publishPendingEvents();

        assertEquals("PUBLISHED", outboxEvent.getStatus());
        assertNotNull(outboxEvent.getPublishedAt());
        assertEquals(1, outboxEvent.getPublishAttempts());

        verify(outboxEventRepository).save(outboxEvent);

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EMAIL_EXCHANGE),
                eq(RabbitMQConfig.EMAIL_ROUTING_KEY),
                eq(emailEvent),
                any(CorrelationData.class)
        );
    }

    @Test
    void shouldKeepEventPendingWhenRabbitMqRejectsMessage()
            throws Exception {

        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc("PENDING"))
                .thenReturn(List.of(outboxEvent));

        when(objectMapper.readValue(
                outboxEvent.getPayload(),
                EmailEvent.class
        )).thenReturn(emailEvent);

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(false, "Broker rejected message")
            );

            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(EmailEvent.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publishPendingEvents();

        assertEquals("PENDING", outboxEvent.getStatus());
        assertEquals(1, outboxEvent.getPublishAttempts());

        verify(outboxEventRepository).save(outboxEvent);
    }

    @Test
    void shouldKeepEventPendingWhenSerializationFails()
            throws Exception {

        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc("PENDING"))
                .thenReturn(List.of(outboxEvent));

        when(objectMapper.readValue(
                outboxEvent.getPayload(),
                EmailEvent.class
        )).thenThrow(new RuntimeException("Invalid JSON"));

        outboxPublisher.publishPendingEvents();

        assertEquals("PENDING", outboxEvent.getStatus());
        assertEquals(1, outboxEvent.getPublishAttempts());

        verify(rabbitTemplate, never()).convertAndSend(
                anyString(),
                anyString(),
                any(EmailEvent.class),
                any(CorrelationData.class)
        );

        verify(outboxEventRepository).save(outboxEvent);
    }

    @Test
    void shouldDoNothingWhenNoPendingEventsExist() {
        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc("PENDING"))
                .thenReturn(List.of());

        outboxPublisher.publishPendingEvents();

        verifyNoInteractions(rabbitTemplate);
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void shouldKeepEventPendingWhenRabbitMqReturnsMessage() throws Exception {
        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc("PENDING"))
                .thenReturn(List.of(outboxEvent));
        when(objectMapper.readValue(outboxEvent.getPayload(), EmailEvent.class))
                .thenReturn(emailEvent);

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.setReturned(new ReturnedMessage(
                    new Message(new byte[0], new MessageProperties()),
                    312,
                    "NO_ROUTE",
                    RabbitMQConfig.EMAIL_EXCHANGE,
                    RabbitMQConfig.EMAIL_ROUTING_KEY
            ));
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(EmailEvent.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publishPendingEvents();

        assertEquals("PENDING", outboxEvent.getStatus());
        assertEquals(1, outboxEvent.getPublishAttempts());
        verify(outboxEventRepository).save(outboxEvent);
    }

    @Test
    void shouldKeepEventPendingWhenExceptionHasNullMessage() throws Exception {
        when(outboxEventRepository
                .findTop100ByStatusOrderByCreatedAtAsc("PENDING"))
                .thenReturn(List.of(outboxEvent));
        when(objectMapper.readValue(outboxEvent.getPayload(), EmailEvent.class))
                .thenThrow(new RuntimeException());

        outboxPublisher.publishPendingEvents();

        assertEquals("PENDING", outboxEvent.getStatus());
        assertEquals(1, outboxEvent.getPublishAttempts());
        verify(outboxEventRepository).save(outboxEvent);
    }
}
