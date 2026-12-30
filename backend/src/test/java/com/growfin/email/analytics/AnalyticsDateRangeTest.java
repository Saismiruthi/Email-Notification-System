
package com.growfin.email.analytics;

import com.growfin.email.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsDateRangeTest {

    @Test
    void shouldCreateRangeForCustomDates() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 7);

        AnalyticsDateRange range = AnalyticsDateRange.of(from, to);

        assertEquals(
                LocalDateTime.of(2026, 12, 1, 0, 0),
                range.start()
        );

        assertEquals(
                LocalDateTime.of(2026, 12, 8, 0, 0),
                range.end()
        );
    }

    @Test
    void shouldRejectWhenOnlyFromDateIsProvided() {
        LocalDate from = LocalDate.of(2026, 12, 1);

        assertThrows(
                InvalidInputException.class,
                () -> AnalyticsDateRange.of(from, null)
        );
    }

    @Test
    void shouldRejectWhenOnlyToDateIsProvided() {
        LocalDate to = LocalDate.of(2026, 12, 7);

        assertThrows(
                InvalidInputException.class,
                () -> AnalyticsDateRange.of(null, to)
        );
    }

    @Test
    void shouldRejectWhenFromDateIsAfterToDate() {
        LocalDate from = LocalDate.of(2026, 12, 8);
        LocalDate to = LocalDate.of(2026, 12, 1);

        assertThrows(
                InvalidInputException.class,
                () -> AnalyticsDateRange.of(from, to)
        );
    }

    @Test
    void shouldCreateDefaultRangeForLastSevenDays() {
        LocalDate today = LocalDate.now();

        AnalyticsDateRange range = AnalyticsDateRange.of(null, null);

        assertEquals(today.minusDays(6).atStartOfDay(), range.start());
        assertEquals(today.plusDays(1).atStartOfDay(), range.end());
    }
}
