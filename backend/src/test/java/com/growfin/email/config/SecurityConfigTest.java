package com.growfin.email.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.util.Collection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void shouldMapJwtRoleClaimToSpringSecurityRole() {
        SecurityConfig securityConfig = new SecurityConfig();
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
}
