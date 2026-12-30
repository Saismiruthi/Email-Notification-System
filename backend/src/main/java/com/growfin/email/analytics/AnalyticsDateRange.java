
package com.growfin.email.analytics;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.growfin.email.exception.InvalidInputException;

public record AnalyticsDateRange(
        LocalDateTime start,
        LocalDateTime end
) {

    public static AnalyticsDateRange of(
            LocalDate fromDate,
            LocalDate toDate
    ) {

        LocalDate today = LocalDate.now();

        // Default: last 7 calendar days including today
        if (fromDate == null && toDate == null) {
            fromDate = today.minusDays(6);
            toDate = today;
        }

        // Both dates must be provided together
        if (fromDate == null || toDate == null) {
            throw new InvalidInputException(
                    "Both fromDate and toDate must be provided"
            );
        }

        if (fromDate.isAfter(toDate)) {
            throw new InvalidInputException(
                    "fromDate cannot be after toDate"
            );
        }

        // Start of first day
        LocalDateTime start = fromDate.atStartOfDay();

        // Exclusive start of the day after the end date
        LocalDateTime end = toDate.plusDays(1).atStartOfDay();

        return new AnalyticsDateRange(start, end);
    }
}
