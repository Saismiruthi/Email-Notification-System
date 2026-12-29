package com.growfin.email.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTemplateRequest(

        @NotBlank(message = "Template name is required")
        @Size(max = 100, message = "Template name must not exceed 100 characters")
        String name,

        @NotBlank(message = "Email subject is required")
        @Size(max = 255, message = "Email subject must not exceed 255 characters")
        String subject,

        @NotBlank(message = "HTML body is required")
        String htmlBody
) {
}