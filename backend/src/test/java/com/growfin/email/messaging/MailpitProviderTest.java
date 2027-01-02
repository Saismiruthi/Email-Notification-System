package com.growfin.email.messaging;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MailpitProviderTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private MailpitProvider mailpitProvider;

    @Test
    void shouldBuildMimeMessageAndSendViaJavaMailSender() throws Exception {
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        mailpitProvider.send(
                "customer@example.com",
                "Order Confirmation",
                "<h1>Hello</h1>"
        );

        verify(mailSender).send(mimeMessage);
        assertEquals("Order Confirmation", mimeMessage.getSubject());
        assertEquals(1, mimeMessage.getAllRecipients().length);
        assertEquals("customer@example.com", mimeMessage.getAllRecipients()[0].toString());
    }

    @Test
    void shouldWrapMessagingExceptionInIllegalStateException() {
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        assertThrows(
                IllegalStateException.class,
                () -> mailpitProvider.send(
                        "bad@@example..com",
                        "Subject",
                        "<p>Body</p>"
                )
        );

        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void shouldPropagateMailSendExceptionFromJavaMailSender() {
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(mimeMessage);

        assertThrows(
                MailSendException.class,
                () -> mailpitProvider.send(
                        "customer@example.com",
                        "Subject",
                        "<p>Body</p>"
                )
        );
    }
}
