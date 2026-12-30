package com.growfin.email.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
}
