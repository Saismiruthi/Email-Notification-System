
package com.growfin.email.controller;

import com.growfin.email.dto.EmailDetailResponse;
import com.growfin.email.dto.EmailHistoryResponse;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.GlobalExceptionHandler;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.service.EmailService;
import com.growfin.email.service.EmailStateTransitionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EmailHistoryControllerTest {

    private EmailService emailService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        emailService = mock(EmailService.class);
        EmailStateTransitionService stateTransitionService =
                mock(EmailStateTransitionService.class);

        EmailController controller = new EmailController(
                emailService,
                stateTransitionService
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnEmailHistory() throws Exception {

        EmailHistoryResponse email = new EmailHistoryResponse(
                1L,
                "customer@example.com",
                "Order confirmed",
                EmailStatus.SENT,
                1,
                0,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        Page<EmailHistoryResponse> page = new PageImpl<>(
                List.of(email),
                PageRequest.of(0, 20),
                1
        );

        when(emailService.getEmailHistory(
                isNull(), isNull(), isNull(), isNull(), eq(0), eq(20)
        )).thenReturn(page);

        mockMvc.perform(get("/api/emails")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].recipient")
                        .value("customer@example.com"))
                .andExpect(jsonPath("$.content[0].status").value("SENT"))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        verify(emailService).getEmailHistory(
                isNull(), isNull(), isNull(), isNull(), eq(0), eq(20)
        );
    }

    @Test
    void shouldFilterEmailHistory() throws Exception {

        when(emailService.getEmailHistory(
                eq(EmailStatus.SENT),
                eq("customer@example.com"),
                isNull(),
                isNull(),
                eq(0),
                eq(10)
        )).thenReturn(Page.empty());

        mockMvc.perform(get("/api/emails")
                        .param("status", "SENT")
                        .param("recipient", "customer@example.com")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void shouldReturnEmailDetails() throws Exception {

        EmailDetailResponse email = new EmailDetailResponse(
                1L,
                "customer@example.com",
                "Order confirmed",
                1L,
                "<h1>Hello John</h1>",
                EmailStatus.SENT,
                1,
                0,
                null,
                LocalDateTime.now(),
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(emailService.getEmailDetails(1L)).thenReturn(email);

        mockMvc.perform(get("/api/emails/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.recipient")
                        .value("customer@example.com"))
                .andExpect(jsonPath("$.renderedBody")
                        .value("<h1>Hello John</h1>"))
                .andExpect(jsonPath("$.status").value("SENT"));

        verify(emailService).getEmailDetails(1L);
    }

    @Test
    void shouldReturnNotFoundForUnknownEmail() throws Exception {

        when(emailService.getEmailDetails(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Email not found with id: 999"
                ));

        mockMvc.perform(get("/api/emails/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/emails/999"))
                .andExpect(jsonPath("$.message")
                        .value("Email not found with id: 999"));

        verify(emailService).getEmailDetails(999L);
    }
}
