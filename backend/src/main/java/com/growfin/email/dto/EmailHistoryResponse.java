
package com.growfin.email.dto;

import com.growfin.email.enums.EmailStatus;
import java.time.LocalDateTime;

public record EmailHistoryResponse(
        Long id,
        String recipient,
        String subject,
        EmailStatus status,
        Integer attemptCount,
        Integer retryCount,
        LocalDateTime createdAt,
        LocalDateTime sentAt
) {}
