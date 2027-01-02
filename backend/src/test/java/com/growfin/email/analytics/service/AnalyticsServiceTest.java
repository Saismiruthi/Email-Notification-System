
package com.growfin.email.analytics.service;

import com.growfin.email.analytics.dto.AnalyticsSummaryResponse;
import com.growfin.email.analytics.dto.DailyEmailActivityResponse;
import com.growfin.email.analytics.repository.EmailAnalyticsRepository;
import com.growfin.email.enums.EmailSourceType;
import com.growfin.email.enums.EmailStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private EmailAnalyticsRepository repository;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void shouldCalculateSummaryCorrectly() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 7);

        when(repository.countEmailsByStatus(
                eq(EmailSourceType.NORMAL),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of(
                new Object[]{EmailStatus.QUEUED, 10L},
                new Object[]{EmailStatus.PROCESSING, 5L},
                new Object[]{EmailStatus.SENT, 70L},
                new Object[]{EmailStatus.FAILED, 10L},
                new Object[]{EmailStatus.CANCELLED, 5L}
        ));

        AnalyticsSummaryResponse response =
                analyticsService.getSummary(from, to);

        assertEquals(100L, response.totalEmails());
        assertEquals(10L, response.queued());
        assertEquals(5L, response.processing());
        assertEquals(70L, response.sent());
        assertEquals(10L, response.failed());
        assertEquals(5L, response.cancelled());
        assertEquals(70.0, response.successRate());

        verify(repository).countEmailsByStatus(
                eq(EmailSourceType.NORMAL),
                eq(from.atStartOfDay()),
                eq(to.plusDays(1).atStartOfDay())
        );
    }

    @Test
    void shouldReturnZeroSummaryWhenThereAreNoEmails() {
        when(repository.countEmailsByStatus(
                eq(EmailSourceType.NORMAL),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of());

        AnalyticsSummaryResponse response =
                analyticsService.getSummary(
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 7)
                );

        assertEquals(0L, response.totalEmails());
        assertEquals(0L, response.queued());
        assertEquals(0L, response.processing());
        assertEquals(0L, response.sent());
        assertEquals(0L, response.failed());
        assertEquals(0L, response.cancelled());
        assertEquals(0.0, response.successRate());
    }

    @Test
    void shouldCalculateDailyActivityAndFillMissingDates() {
        LocalDate firstDay = LocalDate.of(2026, 12, 1);
        LocalDate thirdDay = LocalDate.of(2026, 12, 3);
        when(repository.findDailyEmailActivity(
                eq(EmailSourceType.NORMAL.name()),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of(
                new Object[]{
                        Date.valueOf(firstDay),
                        EmailStatus.SENT,
                        10L
                },
                new Object[]{
                        Date.valueOf(firstDay),
                        EmailStatus.FAILED,
                        2L
                },
                new Object[]{
                        Date.valueOf(thirdDay),
                        EmailStatus.QUEUED,
                        5L
                }
        ));

        List<DailyEmailActivityResponse> response =
                analyticsService.getDailyActivity(
                        firstDay,
                        LocalDate.of(2026, 12, 3)
                );

        assertEquals(3, response.size());

        // December 1
        assertEquals(firstDay, response.get(0).date());
        assertEquals(0L, response.get(0).queued());
        assertEquals(10L, response.get(0).sent());
        assertEquals(2L, response.get(0).failed());

        // December 2 - no emails
        assertEquals(LocalDate.of(2026, 12, 2), response.get(1).date());
        assertEquals(0L, response.get(1).queued());
        assertEquals(0L, response.get(1).processing());
        assertEquals(0L, response.get(1).sent());
        assertEquals(0L, response.get(1).failed());
        assertEquals(0L, response.get(1).cancelled());

        // December 3
        assertEquals(thirdDay, response.get(2).date());
        assertEquals(5L, response.get(2).queued());
    }

    @Test
    void shouldReturnZeroActivityForEntireDateRangeWhenNoEmailsExist() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 3);

        when(repository.findDailyEmailActivity(
                eq(EmailSourceType.NORMAL.name()),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of());

        List<DailyEmailActivityResponse> response =
                analyticsService.getDailyActivity(from, to);

        assertEquals(3, response.size());

        for (DailyEmailActivityResponse day : response) {
            assertEquals(0L, day.queued());
            assertEquals(0L, day.processing());
            assertEquals(0L, day.sent());
            assertEquals(0L, day.failed());
            assertEquals(0L, day.cancelled());
        }
    }

    @Test
    void shouldSupportLocalDateAndLocalDateTimeFromDailyActivityQuery() {
        LocalDate day1 = LocalDate.of(2026, 12, 1);
        LocalDate day2 = LocalDate.of(2026, 12, 2);
        when(repository.findDailyEmailActivity(
                eq(EmailSourceType.NORMAL.name()),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of(
                new Object[]{day1, EmailStatus.SENT, 4L},
                new Object[]{day2.atTime(9, 30), EmailStatus.FAILED, 1L}
        ));

        List<DailyEmailActivityResponse> response =
                analyticsService.getDailyActivity(day1, day2);

        assertEquals(2, response.size());
        assertEquals(day1, response.get(0).date());
        assertEquals(4L, response.get(0).sent());
        assertEquals(day2, response.get(1).date());
        assertEquals(1L, response.get(1).failed());
    }

    @Test
    void shouldThrowExceptionForUnsupportedDateTypeInDailyActivity() {
        LocalDate day = LocalDate.of(2026, 12, 1);
        when(repository.findDailyEmailActivity(
                eq(EmailSourceType.NORMAL.name()),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.<Object[]>of(
                new Object[]{"2026-12-01", EmailStatus.SENT, 1L}
        ));

        assertThrows(
                IllegalStateException.class,
                () -> analyticsService.getDailyActivity(day, day)
        );
    }
    @Test
    void shouldCalculateSummaryWithStringStatusFromNativeQuery() {

        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 7);

        when(repository.countEmailsByStatus(
                eq(EmailSourceType.NORMAL),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of(
                new Object[]{"SENT", 70L},
                new Object[]{"FAILED", 10L}
        ));

        AnalyticsSummaryResponse response =
                analyticsService.getSummary(from, to);

        assertEquals(80L, response.totalEmails());
        assertEquals(70L, response.sent());
        assertEquals(10L, response.failed());
        assertEquals(87.5, response.successRate());
    }
    @Test
    void shouldHandleStringStatusFromNativeDailyQuery() {

        LocalDate day = LocalDate.of(2026, 12, 1);

        when(repository.findDailyEmailActivity(
                eq(EmailSourceType.NORMAL.name()),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(List.of(
                new Object[]{Date.valueOf(day), "SENT", 4L},
                new Object[]{Date.valueOf(day), "FAILED", 2L}
        ));

        List<DailyEmailActivityResponse> response =
                analyticsService.getDailyActivity(day, day);

        assertEquals(1, response.size());
        assertEquals(4L, response.get(0).sent());
        assertEquals(2L, response.get(0).failed());
    }
}
