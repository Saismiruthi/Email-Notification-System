
package com.growfin.email.analytics.dto;

public record AnalyticsSummaryResponse(
        long totalEmails,
        long queued,
        long processing,
        long sent,
        long failed,
        long cancelled,
        double successRate
) {}