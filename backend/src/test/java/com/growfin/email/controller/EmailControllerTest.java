
package com.growfin.email.controller;

import com.growfin.email.dto.EmailOperationResponse;
import com.growfin.email.dto.SendEmailResponse;
import com.growfin.email.dto.TestEmailResponse;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.exception.GlobalExceptionHandler;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.service.EmailService;
import com.growfin.email.service.EmailStateTransitionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EmailControllerTest {

    private EmailService emailService;
    private EmailStateTransitionService stateTransitionService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        emailService = mock(EmailService.class);
        stateTransitionService = mock(EmailStateTransitionService.class);

        EmailController controller = new EmailController(
                emailService,
                stateTransitionService
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldAcceptEmailRequest() throws Exception {
        when(emailService.sendEmail(any()))
                .thenReturn(new SendEmailResponse(1L, EmailStatus.QUEUED));

        mockMvc.perform(post("/api/emails")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "customer@example.com",
                                  "templateId": 1,
                                  "variables": {
                                    "name": "John",
                                    "orderId": "ORD-101"
                                  }
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("QUEUED"));

        verify(emailService).sendEmail(any());
    }

    @Test
    void shouldAcceptTestEmailRequest() throws Exception {
        when(emailService.sendTestEmail(any()))
                .thenReturn(new TestEmailResponse(
                        11L,
                        EmailStatus.QUEUED,
                        true
                ));

        mockMvc.perform(post("/api/emails/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "tester@example.com",
                                  "templateName": "Order Confirmation",
                                  "variables": {
                                    "name": "Tester"
                                  }
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.testEmail").value(true));

        verify(emailService).sendTestEmail(any());
    }

    @Test
    void shouldRejectInvalidTestEmailRecipient() throws Exception {
        mockMvc.perform(post("/api/emails/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "invalid",
                                  "templateName": "Order Confirmation",
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.recipient").exists());

        verifyNoInteractions(emailService);
    }

    @Test
    void shouldRejectTestEmailWithBothTemplateIdentifiers() throws Exception {
        mockMvc.perform(post("/api/emails/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "tester@example.com",
                                  "templateName": "Order Confirmation",
                                  "templateId": 1,
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

        verifyNoInteractions(emailService);
    }

    @Test
    void shouldRejectInvalidRecipient() throws Exception {
        mockMvc.perform(post("/api/emails")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "invalid-email",
                                  "templateId": 1,
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.recipient").exists())
                .andExpect(jsonPath("$.path").value("/api/emails"));

        verifyNoInteractions(emailService);
    }

    @Test
    void shouldRejectMissingTemplateId() throws Exception {
        mockMvc.perform(post("/api/emails")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "customer@example.com",
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(emailService);
    }

    @Test
    void shouldReturnNotFoundForUnknownTemplate() throws Exception {
        when(emailService.sendEmail(any()))
                .thenThrow(new ResourceNotFoundException(
                        "Template not found with id: 99"));

        mockMvc.perform(post("/api/emails")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "customer@example.com",
                                  "templateId": 99,
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/emails"));
    }

    @Test
    void shouldCancelEmail() throws Exception {
        when(stateTransitionService.cancel(10L, "No longer needed"))
                .thenReturn(new EmailOperationResponse(
                        10L,
                        EmailStatus.CANCELLED,
                        "CANCEL"
                ));

        mockMvc.perform(post("/api/emails/10/cancel")
                        .param("reason", "No longer needed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailId").value(10))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.operation").value("CANCEL"));

        verify(stateTransitionService).cancel(10L, "No longer needed");
    }

    @Test
    void shouldRetryEmailAndReturnConflictOnInvalidState() throws Exception {
        when(stateTransitionService.retry(10L, "Retry"))
                .thenReturn(new EmailOperationResponse(
                        10L,
                        EmailStatus.QUEUED,
                        "RETRY"
                ));

        mockMvc.perform(post("/api/emails/10/retry")
                        .param("reason", "Retry"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailId").value(10))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.operation").value("RETRY"));

        when(stateTransitionService.retry(11L, null))
                .thenThrow(new InvalidStateException("Cannot retry"));

        mockMvc.perform(post("/api/emails/11/retry"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATE"));
    }
}
