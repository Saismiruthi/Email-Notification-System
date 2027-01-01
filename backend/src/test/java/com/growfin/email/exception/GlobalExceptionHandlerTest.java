package com.growfin.email.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnTypedNotFoundResponse() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Missing resource"))
                .andExpect(jsonPath("$.path").value("/test/not-found"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void shouldReturnTypedConflictResponse() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATE"));
    }

    @Test
    void shouldReturnSafeUnexpectedErrorResponse() throws Exception {
        mockMvc.perform(get("/test/internal"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected error occurred"))
                .andExpect(jsonPath("$.path").value("/test/internal"));
    }

    @Test
    void shouldReturnUnauthenticatedForMissingCredentials() throws Exception {
        mockMvc.perform(get("/test/unauthenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value("/test/unauthenticated"));
    }

    @Test
    void shouldReturnUnauthenticatedForUnauthenticatedException() throws Exception {
        mockMvc.perform(get("/test/unauthenticated-exception"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("Bad credentials"));
    }

    @Test
    void shouldReturnForbiddenForForbiddenOperationException() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void shouldReturnConflictForDuplicateResourceException() throws Exception {
        mockMvc.perform(get("/test/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"))
                .andExpect(jsonPath("$.message").value("Already exists"));
    }

    @Test
    void shouldMapResponseStatusExceptionsToStandardErrorCodes() throws Exception {
        mockMvc.perform(get("/test/status/401"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/test/status/403"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        mockMvc.perform(get("/test/status/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));
        mockMvc.perform(get("/test/status/409"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));
        mockMvc.perform(get("/test/status/503"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("REQUEST_FAILED"));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Missing resource");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new InvalidStateException("Invalid state");
        }

        @GetMapping("/test/internal")
        void internal() {
            throw new IllegalStateException("database password=db-secret");
        }

        @GetMapping("/test/unauthenticated")
        void unauthenticated() {
            throw new AuthenticationCredentialsNotFoundException("Missing");
        }

        @GetMapping("/test/unauthenticated-exception")
        void unauthenticatedException() {
            throw new UnauthenticatedException("Bad credentials");
        }

        @GetMapping("/test/forbidden")
        void forbidden() {
            throw new ForbiddenOperationException("Forbidden");
        }

        @GetMapping("/test/duplicate")
        void duplicate() {
            throw new DuplicateResourceException("Already exists");
        }

        @GetMapping("/test/status/401")
        void status401() {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized");
        }

        @GetMapping("/test/status/403")
        void status403() {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
        }

        @GetMapping("/test/status/404")
        void status404() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        }

        @GetMapping("/test/status/409")
        void status409() {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Conflict");
        }

        @GetMapping("/test/status/503")
        void status503() {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Unavailable");
        }
    }
}
