package com.growfin.email.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    @Mock
    private JwtEncoder jwtEncoder;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(jwtEncoder);
        ReflectionTestUtils.setField(jwtService, "issuer", "email-notification-system");
        ReflectionTestUtils.setField(jwtService, "expiration", 3600000L);
    }

    @Test
    void shouldGenerateSignedJwtWithExpectedClaimsAndExpiry() {
        Jwt encodedJwt = new Jwt(
                "signed.jwt.token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("sub", "user@example.com")
        );
        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(encodedJwt);

        String token = jwtService.generateToken("user@example.com", "ADMIN");

        assertEquals("signed.jwt.token", token);

        ArgumentCaptor<JwtEncoderParameters> captor =
                ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(captor.capture());

        JwtEncoderParameters params = captor.getValue();
        assertEquals(SignatureAlgorithm.RS256, params.getJwsHeader().getAlgorithm());

        JwtClaimsSet claims = params.getClaims();
        assertEquals("email-notification-system", claims.getClaimAsString("iss"));
        assertEquals("user@example.com", claims.getSubject());
        assertEquals("ADMIN", claims.getClaimAsString("role"));
        assertNotNull(claims.getIssuedAt());
        assertEquals(
                3600L,
                ChronoUnit.SECONDS.between(claims.getIssuedAt(), claims.getExpiresAt())
        );
    }
}
