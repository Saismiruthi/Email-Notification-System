package com.growfin.email.service;

import com.growfin.email.dto.EmailDetailResponse;
import com.growfin.email.entity.EmailMessage;
import com.growfin.email.repository.EmailMessageRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailOwnershipTest {

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @InjectMocks
    private EmailService emailService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRestrictUserEmailDetailsToOwnedRecords() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("user@example.com")
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        jwt,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                )
        );

        EmailMessage email = new EmailMessage();
        email.setId(1L);
        email.setRecipient("customer@example.com");
        email.setSubject("Order confirmed");
        email.setOwnerEmail("user@example.com");
        when(emailMessageRepository.findByIdAndOwnerEmail(
                1L,
                "user@example.com"
        )).thenReturn(Optional.of(email));

        EmailDetailResponse response =
                emailService.getEmailDetails(1L);

        assertEquals(1L, response.id());
    }
}
