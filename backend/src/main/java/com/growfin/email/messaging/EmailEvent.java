package com.growfin.email.messaging;

public record EmailEvent(
        Long emailMessageId,
        String eventType,
        int retryCount
) {
}