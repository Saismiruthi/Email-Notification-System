
package com.growfin.email;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.entity.EmailTemplate;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.outbox.OutboxEvent;
import com.growfin.email.outbox.OutboxEventRepository;
import com.growfin.email.outbox.OutboxPublisher;
import com.growfin.email.repository.EmailMessageRepository;
import com.growfin.email.repository.EmailTemplateRepository;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmailTemplateRepository templateRepository;

    @Autowired
    private EmailMessageRepository emailRepository;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @MockitoBean
    private OutboxPublisher outboxPublisher;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private JavaMailSender javaMailSender;

    @Test
    void shouldCreateEmailAndPersistEmailAndOutboxEvent()
            throws Exception {

        EmailTemplate template = new EmailTemplate();
        template.setName("Integration Test Template");
        template.setSubject("Welcome {{name}}");
        template.setHtmlBody("<h1>Hello {{name}}</h1>");

        EmailTemplate savedTemplate =
                templateRepository.saveAndFlush(template);

        mockMvc.perform(post("/api/emails")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("integration@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "customer@example.com",
                                  "templateId": %d,
                                  "variables": {
                                    "name": "Customer"
                                  }
                                }
                                """.formatted(savedTemplate.getId())))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.status").value("QUEUED"));

        EmailMessage savedEmail = emailRepository
                .findAll()
                .stream()
                .filter(email ->
                        "customer@example.com".equals(email.getRecipient()))
                .findFirst()
                .orElseThrow();

        assertEquals(EmailStatus.QUEUED, savedEmail.getStatus());
        assertEquals("Welcome Customer", savedEmail.getSubject());
        assertEquals(
                "<h1>Hello Customer</h1>",
                savedEmail.getRenderedBody()
        );
        assertEquals(
                "integration@example.com",
                savedEmail.getOwnerEmail()
        );


        OutboxEvent savedEvent = outboxRepository
                .findAll()
                .stream()
                .filter(event -> "EMAIL_SEND".equals(event.getEventType()))
                .filter(event -> event.getPayload() != null)
                .filter(event -> event.getPayload().contains(
                        savedEmail.getId().toString()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Outbox event for the saved email was not found"));

        assertEquals("PENDING", savedEvent.getStatus());

        assertTrue(savedEvent.getPayload().contains(
                savedEmail.getId().toString()
        ));
    }

    @Test
    void shouldRejectEmailWithInvalidRecipient() throws Exception {

        long emailCountBefore = emailRepository.count();
        long outboxCountBefore = outboxRepository.count();

        mockMvc.perform(post("/api/emails")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("integration@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "invalid-email",
                                  "templateId": 1,
                                  "variables": {
                                    "name": "Customer"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(emailRepository.count())
                .isEqualTo(emailCountBefore);

        assertThat(outboxRepository.count())
                .isEqualTo(outboxCountBefore);
    }


    @Test
    void shouldRejectEmailWithMissingRequiredFields() throws Exception {

        long emailCountBefore = emailRepository.count();
        long outboxCountBefore = outboxRepository.count();

        mockMvc.perform(post("/api/emails")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("integration@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "templateId": 1,
                                "variables": {
                                    "name": "Customer"
                                }
                            }
                            """))
                .andExpect(status().isBadRequest());

        assertThat(emailRepository.count()).isEqualTo(emailCountBefore);
        assertThat(outboxRepository.count()).isEqualTo(outboxCountBefore);
    }


    @Test
    void shouldRetrieveEmailHistoryForAuthenticatedUser() throws Exception {

        EmailTemplate template = new EmailTemplate();
        template.setName("History Integration Template");
        template.setSubject("History {{name}}");
        template.setHtmlBody("<h1>Hello {{name}}</h1>");

        EmailTemplate savedTemplate = templateRepository.saveAndFlush(template);

        mockMvc.perform(post("/api/emails")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("history@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "recipient": "history-customer@example.com",
                                "templateId": %d,
                                "variables": {
                                    "name": "Customer"
                                }
                            }
                            """.formatted(savedTemplate.getId())))
                .andExpect(status().isAccepted());

        mockMvc.perform(get("/api/emails")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("history@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath(
                        "$.content[0].recipient"
                ).value("history-customer@example.com"));
    }


    @Test
    void shouldPreventUserFromAccessingAnotherUsersEmail() throws Exception {

        EmailTemplate template = new EmailTemplate();
        template.setName("Ownership Integration Template");
        template.setSubject("Ownership Test");
        template.setHtmlBody("<h1>Ownership Test</h1>");

        EmailTemplate savedTemplate = templateRepository.saveAndFlush(template);

        String response = mockMvc.perform(post("/api/emails")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("user-a@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "recipient": "ownership-customer@example.com",
                                "templateId": %d,
                                "variables": {}
                            }
                            """.formatted(savedTemplate.getId())))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long emailId = new tools.jackson.databind.ObjectMapper()
                .readTree(response)
                .get("id")
                .asLong();

        mockMvc.perform(get("/api/emails/{id}", emailId)
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt
                                        .subject("user-b@example.com")
                                        .claim("role", "USER"))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isNotFound());
    }

}
