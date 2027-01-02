
package com.growfin.email.service;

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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailRetryServiceTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private DeadLetterService deadLetterService;

    @InjectMocks
    private EmailRetryService emailRetryService;

    private EmailEvent event;

    @BeforeEach
    void setUp() {
        event = new EmailEvent(10L, "EMAIL_SEND", 1);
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
    void shouldPublishMessageToRetryQueue() {
        acknowledgeRabbitMessage();

        emailRetryService.handleFailure(event);

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EMAIL_EXCHANGE),
                eq(RabbitMQConfig.EMAIL_RETRY_ROUTING_KEY),
                eq(event),
                any(CorrelationData.class)
        );

        verifyNoInteractions(deadLetterService);
    }

    @Test
    void shouldMoveMessageToDeadLetterQueueAfterMaximumRetries() {
        EmailEvent exhaustedEvent =
                new EmailEvent(10L, "EMAIL_SEND", 6);

        acknowledgeRabbitMessage();

        emailRetryService.handleFailure(exhaustedEvent);

        verify(deadLetterService).recordDeadLetter(
                exhaustedEvent,
                "Maximum retry attempts exceeded"
        );

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EMAIL_DLX),
                eq(RabbitMQConfig.EMAIL_DLQ_ROUTING_KEY),
                eq(exhaustedEvent),
                any(CorrelationData.class)
        );
    }

    @Test
    void shouldThrowExceptionWhenRabbitMqRejectsMessage() {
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

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> emailRetryService.handleFailure(event)
        );

        assertTrue(exception.getMessage().contains("Failed to publish"));

        verifyNoInteractions(deadLetterService);
    }

    @Test
    void shouldPublishToRetryQueueAtMaxRetryBoundary() {
        EmailEvent boundaryEvent = new EmailEvent(
                10L,
                "EMAIL_SEND",
                EmailStateTransitionService.MAX_RETRIES
        );
        acknowledgeRabbitMessage();

        emailRetryService.handleFailure(boundaryEvent);

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EMAIL_EXCHANGE),
                eq(RabbitMQConfig.EMAIL_RETRY_ROUTING_KEY),
                eq(boundaryEvent),
                any(CorrelationData.class)
        );
        verifyNoInteractions(deadLetterService);
    }

    @Test
    void shouldMarkEmailPermanentlyFailedAfterMovingToDlq() {
        EmailEvent exhaustedEvent =
                new EmailEvent(10L, "EMAIL_SEND", 6);
        acknowledgeRabbitMessage();

        emailRetryService.handleFailure(exhaustedEvent);

        verify(deadLetterService).markEmailPermanentlyFailed(
                10L,
                "Maximum retry attempts exceeded"
        );
    }

    @Test
    void shouldThrowExceptionWhenRabbitMqReturnsMessage() {
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.setReturned(new ReturnedMessage(
                    new Message(new byte[0], new MessageProperties()),
                    312,
                    "NO_ROUTE",
                    RabbitMQConfig.EMAIL_EXCHANGE,
                    RabbitMQConfig.EMAIL_RETRY_ROUTING_KEY
            ));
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

        assertThrows(
                IllegalStateException.class,
                () -> emailRetryService.handleFailure(event)
        );
    }
}
