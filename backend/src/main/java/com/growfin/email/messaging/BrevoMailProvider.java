
package com.growfin.email.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(
        prefix = "app.mail",
        name = "provider",
        havingValue = "brevo"
)
public class BrevoMailProvider implements MailProvider {

    private final RestClient restClient;
    private final String senderEmail;
    private final String senderName;

    public BrevoMailProvider(
            RestClient.Builder restClientBuilder,
            @Value("${app.mail.brevo.api-key:}") String apiKey,
            @Value("${app.mail.brevo.sender-email:}") String senderEmail,
            @Value("${app.mail.brevo.sender-name:Growfin Email Notification}")
            String senderName
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "BREVO_API_KEY is required when MAIL_PROVIDER=brevo"
            );
        }

        if (senderEmail == null || senderEmail.isBlank()) {
            throw new IllegalStateException(
                    "BREVO_SENDER_EMAIL is required when MAIL_PROVIDER=brevo"
            );
        }

        this.senderEmail = senderEmail;
        this.senderName = senderName;

        this.restClient = restClientBuilder
                .baseUrl("https://api.brevo.com/v3")
                .defaultHeader("api-key", apiKey)
                .build();
    }

    @Override
    public void send(
            String recipient,
            String subject,
            String htmlBody
    ) {
        Map<String, Object> payload = Map.of(
                "sender", Map.of(
                        "name", senderName,
                        "email", senderEmail
                ),
                "to", List.of(
                        Map.of("email", recipient)
                ),
                "subject", subject,
                "htmlContent", htmlBody
        );

        try {
            restClient.post()
                    .uri("/smtp/email")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientResponseException exception) {
            throw new IllegalStateException(
                    "Brevo rejected email delivery. HTTP status: "
                            + exception.getStatusCode().value(),
                    exception
            );

        } catch (RestClientException exception) {
            throw new IllegalStateException(
                    "Unable to communicate with Brevo email API",
                    exception
            );
        }
    }
}
