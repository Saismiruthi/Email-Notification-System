
package com.growfin.email.controller;

import com.growfin.email.dto.SendEmailRequest;
import com.growfin.email.dto.SendEmailResponse;
import com.growfin.email.dto.EmailOperationResponse;
import com.growfin.email.dto.EmailHistoryResponse;
import com.growfin.email.dto.EmailHistoryCursorResponse;
import com.growfin.email.dto.EmailDetailResponse;
import com.growfin.email.dto.TestEmailRequest;
import com.growfin.email.dto.TestEmailResponse;

import com.growfin.email.enums.EmailStatus;

import com.growfin.email.service.EmailService;
import com.growfin.email.service.EmailStateTransitionService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.web.PagedModel;

import org.springframework.format.annotation.DateTimeFormat;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/emails")
public class EmailController {

    private final EmailService emailService;
    private final EmailStateTransitionService stateTransitionService;

    public EmailController(
            EmailService emailService,
            EmailStateTransitionService stateTransitionService
    ) {
        this.emailService = emailService;
        this.stateTransitionService = stateTransitionService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<SendEmailResponse> sendEmail(
            @Valid @RequestBody SendEmailRequest request
    ) {

        SendEmailResponse response = emailService.sendEmail(request);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(response);
    }

    @PostMapping("/test")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<TestEmailResponse> sendTestEmail(
            @Valid @RequestBody TestEmailRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(emailService.sendTestEmail(request));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<EmailOperationResponse> cancelEmail(
            @PathVariable Long id,
            @RequestParam(required = false) String reason
    ) {
        return ResponseEntity.ok(
                stateTransitionService.cancel(id, reason)
        );
    }

    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAnyRole('USER', 'SUPPORT', 'ADMIN')")
    public ResponseEntity<EmailOperationResponse> retryEmail(
            @PathVariable Long id,
            @RequestParam(required = false) String reason
    ) {
        return ResponseEntity.ok(
                stateTransitionService.retry(id, reason)
        );
    }

    // Existing numbered pagination endpoint (kept for compatibility)
    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'SUPPORT', 'ADMIN')")
    public ResponseEntity<PagedModel<EmailHistoryResponse>> getEmailHistory(
            @RequestParam(required = false) EmailStatus status,
            @RequestParam(required = false) String recipient,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime toDate,

            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {

        Page<EmailHistoryResponse> result =
                emailService.getEmailHistory(
                        status,
                        recipient,
                        fromDate,
                        toDate,
                        page,
                        size
                );

        return ResponseEntity.ok(new PagedModel<>(result));
    }

    // New cursor-based pagination endpoint
    @GetMapping("/cursor")
    @PreAuthorize("hasAnyRole('USER', 'SUPPORT', 'ADMIN')")
    public ResponseEntity<EmailHistoryCursorResponse> getEmailHistoryCursor(
            @RequestParam(required = false) EmailStatus status,
            @RequestParam(required = false) String recipient,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime toDate,

            @RequestParam(required = false) String cursor,

            @RequestParam(defaultValue = "20") int size
    ) {

        EmailHistoryCursorResponse result =
                emailService.getEmailHistoryCursor(
                        status,
                        recipient,
                        fromDate,
                        toDate,
                        cursor,
                        size
                );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER', 'SUPPORT', 'ADMIN')")
    public ResponseEntity<EmailDetailResponse> getEmailDetails(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                emailService.getEmailDetails(id)
        );
    }
}
