package com.growfin.email.dto;

import java.time.LocalDateTime;

public record TemplateResponse(
        Long id,
        String name,
        String subject,
        String htmlBody,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}