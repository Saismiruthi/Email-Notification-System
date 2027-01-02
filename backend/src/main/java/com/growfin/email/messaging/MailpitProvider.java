package com.growfin.email.messaging;

import lombok.RequiredArgsConstructor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;


@Component
@ConditionalOnProperty(
        prefix = "app.mail",
        name = "provider",
        havingValue = "mailpit",
        matchIfMissing = true
)
@RequiredArgsConstructor
public class MailpitProvider implements MailProvider {

    private final JavaMailSender mailSender;

    @Override
    public void send(
            String recipient,
            String subject,
            String htmlBody
    ) {
        try {
            MimeMessage message = mailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);

        } catch (MessagingException exception) {
            throw new IllegalStateException(
                    "Unable to create email message", exception);
        }
    }
}
