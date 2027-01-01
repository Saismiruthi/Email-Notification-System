package com.growfin.email.service;

import com.growfin.email.dto.AuthResponse;
import com.growfin.email.dto.LoginRequest;
import com.growfin.email.dto.RegisterRequest;
import com.growfin.email.entity.User;
import com.growfin.email.exception.DuplicateResourceException;
import com.growfin.email.exception.UnauthenticatedException;
import com.growfin.email.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRegisterUserWithNormalizedEmailAndEncodedPassword() {
        RegisterRequest request = new RegisterRequest(
                "  Alice.Smith@Example.COM ",
                "PlainSecret123"
        );
        when(userRepository.existsByEmail("alice.smith@example.com"))
                .thenReturn(false);
        when(passwordEncoder.encode("PlainSecret123"))
                .thenReturn("encoded-hash");

        authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("alice.smith@example.com", saved.getEmail());
        assertEquals("encoded-hash", saved.getPassword());
        assertEquals("USER", saved.getRole());
    }

    @Test
    void shouldRejectDuplicateEmailRegistration() {
        RegisterRequest request = new RegisterRequest(
                "Alice@Example.com",
                "PlainSecret123"
        );
        when(userRepository.existsByEmail("alice@example.com"))
                .thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldLoginActiveUserAndReturnBearerToken() {
        User user = new User();
        user.setEmail("alice@example.com");
        user.setPassword("encoded-hash");
        user.setRole("ADMIN");
        user.setEnabled(true);

        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("PlainSecret123", "encoded-hash"))
                .thenReturn(true);
        when(jwtService.generateToken("alice@example.com", "ADMIN"))
                .thenReturn("jwt-token-value");

        AuthResponse response = authService.login(
                new LoginRequest("  ALICE@example.com ", "PlainSecret123")
        );

        assertEquals("jwt-token-value", response.accessToken());
        assertEquals("Bearer", response.tokenType());
    }

    @Test
    void shouldRejectLoginWhenUserNotFound() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                UnauthenticatedException.class,
                () -> authService.login(
                        new LoginRequest("missing@example.com", "secret123")
                )
        );
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectLoginWhenPasswordDoesNotMatch() {
        User user = new User();
        user.setEmail("alice@example.com");
        user.setPassword("encoded-hash");
        user.setRole("USER");
        user.setEnabled(true);

        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded-hash"))
                .thenReturn(false);

        assertThrows(
                UnauthenticatedException.class,
                () -> authService.login(
                        new LoginRequest("alice@example.com", "wrong-password")
                )
        );
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectLoginWhenUserIsDisabled() {
        User user = new User();
        user.setEmail("alice@example.com");
        user.setPassword("encoded-hash");
        user.setRole("USER");
        user.setEnabled(false);

        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("PlainSecret123", "encoded-hash"))
                .thenReturn(true);

        assertThrows(
                UnauthenticatedException.class,
                () -> authService.login(
                        new LoginRequest("alice@example.com", "PlainSecret123")
                )
        );
        verifyNoInteractions(jwtService);
    }
}
