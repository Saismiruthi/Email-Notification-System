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
        LocalDateTime lastReplayedAt,
        String replayRequestedBy,
        LocalDateTime replayRequestedAt,
        String replayOutcome,
        Long replayOutboxEventId
) {
    public DeadLetterResponse(
            Long id,
            Long emailMessageId,
            String eventType,
            String status,
            String failureReason,
            Integer replayCount,
            LocalDateTime createdAt,
            LocalDateTime lastReplayedAt
    ) {
        this(
                id,
                emailMessageId,
                eventType,
                status,
                failureReason,
                replayCount,
                createdAt,
                lastReplayedAt,
                null,
                null,
                null,
                null
        );
    }
}
