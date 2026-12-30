
package com.growfin.email.analytics.dto;

import java.time.LocalDate;

public record DailyEmailActivityResponse(
        LocalDate date,
        long queued,
        long processing,
        long sent,
        long failed,
        long cancelled
) {}