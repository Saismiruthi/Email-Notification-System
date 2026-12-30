package com.growfin.email.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record SendEmailRequest(

        @NotBlank(message = "Recipient email is required")
        @Email(message = "Invalid recipient email address")
        String recipient,

        String templateName,

        @Positive(message = "Template ID must be positive")
        Long templateId,

        @NotNull(message = "Template variables are required")
        Map<String, Object> variables
) {
    public SendEmailRequest(
            String recipient,
            Long templateId,
            Map<String, Object> variables
    ) {
        this(recipient, null, templateId, variables);
    }

    @AssertTrue(message = "Provide exactly one of templateName or templateId")
    public boolean isValidTemplateIdentifier() {
        return (templateName != null && !templateName.isBlank())
                != (templateId != null);
    }
}