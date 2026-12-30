package com.growfin.email.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import com.growfin.email.dto.TestEmailResponse;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.service.EmailService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmailService emailService;

    @Test
    void shouldReturnStandardUnauthorizedResponseWithoutToken()
            throws Exception {
        mockMvc.perform(get("/api/emails"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value(
                        "Authentication is required"
                ))
                .andExpect(jsonPath("$.path").value("/api/emails"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void shouldReturnStandardForbiddenResponseForMissingRole()
            throws Exception {
        mockMvc.perform(get("/api/dlq")
                        .with(jwt().jwt(jwt -> jwt
                                .subject("support@example.com")
                                .claim("role", "SUPPORT")
                        ))
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value(
                        "You do not have permission to perform this operation"
                ))
                .andExpect(jsonPath("$.path").value("/api/dlq"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void shouldAllowUserToSendTestEmail() throws Exception {
        when(emailService.sendTestEmail(any()))
                .thenReturn(new TestEmailResponse(
                        20L,
                        EmailStatus.QUEUED,
                        true
                ));
        mockMvc.perform(post("/api/emails/test")
                        .with(user("user@example.com").roles("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "tester@example.com",
                                  "templateName": "Order Confirmation",
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.testEmail").value(true));
    }

    @Test
    void shouldAllowAdminToSendTestEmail() throws Exception {
        when(emailService.sendTestEmail(any()))
                .thenReturn(new TestEmailResponse(
                        21L,
                        EmailStatus.QUEUED,
                        true
                ));
        mockMvc.perform(post("/api/emails/test")
                        .with(user("admin@example.com").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "tester@example.com",
                                  "templateName": "Order Confirmation",
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.testEmail").value(true));
    }

    @Test
    void shouldDenySupportFromSendingTestEmail() throws Exception {
        mockMvc.perform(post("/api/emails/test")
                        .with(jwt().jwt(jwt -> jwt
                                .subject("support@example.com")
                                .claim("role", "SUPPORT")
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "tester@example.com",
                                  "templateName": "Order Confirmation",
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectUnauthenticatedTestEmailRequest() throws Exception {
        mockMvc.perform(post("/api/emails/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "tester@example.com",
                                  "templateName": "Order Confirmation",
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
    }
}
