package com.growfin.email.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.util.Collection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void shouldMapJwtRoleClaimToSpringSecurityRole() {
        SecurityConfig securityConfig =
                new SecurityConfig(tools.jackson.databind.json.JsonMapper.builder().build());
        JwtAuthenticationConverter converter =
                securityConfig.jwtAuthenticationConverter();
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("user@example.com")
                .claims(claims -> claims.putAll(Map.of("role", "SUPPORT")))
                .build();

        Collection<GrantedAuthority> authorities =
                converter.convert(jwt).getAuthorities();

        assertTrue(authorities.stream()
                .anyMatch(authority ->
                        "ROLE_SUPPORT".equals(authority.getAuthority())));
    }

    @Test
    void shouldWriteStandardUnauthenticatedSecurityError() throws Exception {
        SecurityConfig securityConfig =
                new SecurityConfig(tools.jackson.databind.json.JsonMapper.builder().build());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/emails");
        MockHttpServletResponse response = new MockHttpServletResponse();

        securityConfig.authenticationEntryPoint().commence(
                        request,
                        response,
                        new org.springframework.security.authentication
                                .BadCredentialsException("Missing")
                );

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"UNAUTHENTICATED\""));
        assertTrue(response.getContentAsString().contains("\"/api/emails\""));
    }

    @Test
    void shouldWriteStandardForbiddenSecurityError() throws Exception {
        SecurityConfig securityConfig =
                new SecurityConfig(tools.jackson.databind.json.JsonMapper.builder().build());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/dlq");
        MockHttpServletResponse response = new MockHttpServletResponse();

        securityConfig.accessDeniedHandler().handle(
                request,
                response,
                new org.springframework.security.access
                        .AccessDeniedException("Denied")
        );

        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"FORBIDDEN\""));
        assertTrue(response.getContentAsString().contains("\"/api/dlq\""));
    }
}
