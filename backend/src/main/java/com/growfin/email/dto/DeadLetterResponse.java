package com.growfin.email.dto;

import java.time.LocalDateTime;

public record DeadLetterResponse(
        Long id,
        Long emailMessageId,
        String eventType,
        String status,
        String failureReason,
        Integer replayCount,
        LocalDateTime createdAt,
        LocalDateTime lastReplayedAt
) {
}
