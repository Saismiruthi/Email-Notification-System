
package com.growfin.email.messaging;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.POST;

class BrevoMailProviderTest {

    private RestClient.Builder builder;
    private MockRestServiceServer server;

    private BrevoMailProvider provider;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();

        provider = new BrevoMailProvider(
                builder,
                "test-api-key",
                "sender@example.com",
                "Growfin Email Notification"
        );
    }

    @Test
    void shouldSendHtmlEmailSuccessfully() {

        server.expect(requestTo(
                        "https://api.brevo.com/v3/smtp/email"
                ))
                .andExpect(method(POST))
                .andExpect(header("api-key", "test-api-key"))
                .andExpect(content().json("""
                        {
                          "sender": {
                            "name": "Growfin Email Notification",
                            "email": "sender@example.com"
                          },
                          "to": [
                            {
                              "email": "recipient@example.com"
                            }
                          ],
                          "subject": "Welcome",
                          "htmlContent": "<h1>Hello</h1>"
                        }
                        """))
                .andRespond(withSuccess(
                        "{\"messageId\":\"test-message-id\"}",
                        MediaType.APPLICATION_JSON
                ));

        provider.send(
                "recipient@example.com",
                "Welcome",
                "<h1>Hello</h1>"
        );

        server.verify();
    }

    @Test
    void shouldThrowExceptionWhenBrevoRejectsEmail() {

        server.expect(requestTo(
                        "https://api.brevo.com/v3/smtp/email"
                ))
                .andRespond(
                        withStatus(HttpStatus.BAD_REQUEST)
                                .contentType(MediaType.APPLICATION_JSON)
                                .body("{\"message\":\"Invalid request\"}")
                );

        assertThrows(
                IllegalStateException.class,
                () -> provider.send(
                        "recipient@example.com",
                        "Welcome",
                        "<h1>Hello</h1>"
                )
        );

        server.verify();
    }

    @Test
    void shouldRejectMissingApiKey() {

        assertThrows(
                IllegalStateException.class,
                () -> new BrevoMailProvider(
                        RestClient.builder(),
                        "",
                        "sender@example.com",
                        "Growfin"
                )
        );
    }

    @Test
    void shouldRejectMissingSenderEmail() {

        assertThrows(
                IllegalStateException.class,
                () -> new BrevoMailProvider(
                        RestClient.builder(),
                        "test-api-key",
                        "",
                        "Growfin"
                )
        );
    }
}
