package com.growfin.email.controller;

import com.growfin.email.dto.SendEmailRequest;
import com.growfin.email.dto.SendEmailResponse;
import com.growfin.email.service.EmailService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/emails")
@RequiredArgsConstructor
public class EmailController {

    private final EmailService emailService;

    @PostMapping
    public ResponseEntity<SendEmailResponse> sendEmail(
            @Valid @RequestBody SendEmailRequest request) {

        SendEmailResponse response = emailService.sendEmail(request);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(response);
    }
}