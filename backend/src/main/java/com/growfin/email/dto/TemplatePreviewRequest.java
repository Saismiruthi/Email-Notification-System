package com.growfin.email.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record TemplatePreviewRequest(

        @NotNull(message = "Variables are required")
        Map<String, Object> variables
) {
}