package com.growfin.email.messaging;

public interface MailProvider {

    void send(
            String recipient,
            String subject,
            String htmlBody
    );
}
