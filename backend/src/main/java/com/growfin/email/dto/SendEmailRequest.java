package com.growfin.email.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record SendEmailRequest(

        @NotBlank(message = "Recipient email is required")
        @Email(message = "Invalid recipient email address")
        String recipient,

        @NotNull(message = "Template ID is required")
        @Positive(message = "Template ID must be positive")
        Long templateId,

        @NotNull(message = "Template variables are required")
        Map<String, Object> variables
) {
}