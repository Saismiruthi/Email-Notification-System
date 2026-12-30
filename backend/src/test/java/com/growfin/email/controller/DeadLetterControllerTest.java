
package com.growfin.email.controller;

import com.growfin.email.dto.DeadLetterResponse;
import com.growfin.email.exception.GlobalExceptionHandler;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.service.DeadLetterService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DeadLetterControllerTest {

    private DeadLetterService deadLetterService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        deadLetterService = mock(DeadLetterService.class);

        DeadLetterController controller =
                new DeadLetterController(deadLetterService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnAllDeadLetters() throws Exception {

        DeadLetterResponse response = new DeadLetterResponse(
                1L,
                101L,
                "EMAIL_SEND",
                "PENDING",
                "SMTP delivery failed",
                0,
                LocalDateTime.now(),
                null
        );

        when(deadLetterService.getAllDeadLetters())
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/dlq")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].emailMessageId").value(101))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].failureReason")
                        .value("SMTP delivery failed"));

        verify(deadLetterService).getAllDeadLetters();
    }

    @Test
    void shouldReturnDeadLetterById() throws Exception {

        DeadLetterResponse response = new DeadLetterResponse(
                1L,
                101L,
                "EMAIL_SEND",
                "PENDING",
                "SMTP delivery failed",
                0,
                LocalDateTime.now(),
                null
        );

        when(deadLetterService.getDeadLetterById(1L))
                .thenReturn(response);

        mockMvc.perform(get("/api/dlq/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.emailMessageId").value(101))
                .andExpect(jsonPath("$.eventType").value("EMAIL_SEND"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(deadLetterService).getDeadLetterById(1L);
    }

    @Test
    void shouldReplayDeadLetter() throws Exception {

        DeadLetterResponse response = new DeadLetterResponse(
                1L,
                101L,
                "EMAIL_SEND",
                "REPLAYED",
                "SMTP delivery failed",
                1,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(deadLetterService.replayDeadLetter(1L))
                .thenReturn(response);

        mockMvc.perform(post("/api/dlq/1/replay")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("REPLAYED"))
                .andExpect(jsonPath("$.replayCount").value(1));

        verify(deadLetterService).replayDeadLetter(1L);
    }

    @Test
    void shouldReturnNotFoundForUnknownDeadLetter() throws Exception {

        when(deadLetterService.getDeadLetterById(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Dead letter message not found with id: 999"
                ));

        mockMvc.perform(get("/api/dlq/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Dead letter message not found with id: 999"));

        verify(deadLetterService).getDeadLetterById(999L);
    }
}
