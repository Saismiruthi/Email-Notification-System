
package com.growfin.email.dto;

import com.growfin.email.enums.EmailStatus;
import java.time.LocalDateTime;

public record EmailDetailResponse(
        Long id,
        String recipient,
        String subject,
        Long templateId,
        String renderedBody,
        EmailStatus status,
        Integer attemptCount,
        Integer retryCount,
        String lastError,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime sentAt
) {}
