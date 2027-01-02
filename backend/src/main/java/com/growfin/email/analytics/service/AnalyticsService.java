
package com.growfin.email.analytics.service;

import com.growfin.email.analytics.AnalyticsDateRange;
import com.growfin.email.analytics.dto.AnalyticsSummaryResponse;
import com.growfin.email.analytics.dto.DailyEmailActivityResponse;
import com.growfin.email.analytics.repository.EmailAnalyticsRepository;
import com.growfin.email.enums.EmailSourceType;
import com.growfin.email.enums.EmailStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private final EmailAnalyticsRepository repository;

    public AnalyticsService(EmailAnalyticsRepository repository) {
        this.repository = repository;
    }

    public AnalyticsSummaryResponse getSummary(
            LocalDate fromDate,
            LocalDate toDate
    ) {
        AnalyticsDateRange range =
                AnalyticsDateRange.of(fromDate, toDate);

        Map<EmailStatus, Long> counts = emptyCounts();

        List<Object[]> results = repository.countEmailsByStatus(
                EmailSourceType.NORMAL,
                range.start(),
                range.end()
        );

        for (Object[] row : results) {
            EmailStatus status = convertToEmailStatus(row[0]);
            long count = ((Number) row[1]).longValue();
            counts.put(status, count);
        }

        long queued = counts.get(EmailStatus.QUEUED);
        long processing = counts.get(EmailStatus.PROCESSING);
        long sent = counts.get(EmailStatus.SENT);
        long failed = counts.get(EmailStatus.FAILED);
        long cancelled = counts.get(EmailStatus.CANCELLED);

        long total = queued + processing + sent + failed + cancelled;

        double successRate = total == 0
                ? 0.0
                : Math.round((sent * 10000.0) / total) / 100.0;

        return new AnalyticsSummaryResponse(
                total,
                queued,
                processing,
                sent,
                failed,
                cancelled,
                successRate
        );
    }

    public List<DailyEmailActivityResponse> getDailyActivity(
            LocalDate fromDate,
            LocalDate toDate
    ) {
        AnalyticsDateRange range =
                AnalyticsDateRange.of(fromDate, toDate);

        LocalDate firstDay = range.start().toLocalDate();
        LocalDate lastDay = range.end().toLocalDate().minusDays(1);

        List<Object[]> results = repository.findDailyEmailActivity(
                EmailSourceType.NORMAL.name(),
                range.start(),
                range.end()
        );

        Map<LocalDate, Map<EmailStatus, Long>> dailyCounts =
                new java.util.HashMap<>();

        for (Object[] row : results) {
            LocalDate date = convertToLocalDate(row[0]);
            EmailStatus status = convertToEmailStatus(row[1]);
            long count = ((Number) row[2]).longValue();

            dailyCounts.computeIfAbsent(date, key -> emptyCounts())
                    .put(status, count);
        }

        List<DailyEmailActivityResponse> response = new ArrayList<>();

        for (LocalDate date = firstDay;
             !date.isAfter(lastDay);
             date = date.plusDays(1)) {

            Map<EmailStatus, Long> counts =
                    dailyCounts.getOrDefault(date, emptyCounts());

            response.add(new DailyEmailActivityResponse(
                    date,
                    counts.get(EmailStatus.QUEUED),
                    counts.get(EmailStatus.PROCESSING),
                    counts.get(EmailStatus.SENT),
                    counts.get(EmailStatus.FAILED),
                    counts.get(EmailStatus.CANCELLED)
            ));
        }

        return response;
    }

    private Map<EmailStatus, Long> emptyCounts() {
        Map<EmailStatus, Long> counts =
                new EnumMap<>(EmailStatus.class);

        for (EmailStatus status : EmailStatus.values()) {
            counts.put(status, 0L);
        }

        return counts;
    }


    private LocalDate convertToLocalDate(Object value) {

        if (value instanceof LocalDate date) {
            return date;
        }

        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }

        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate();
        }

        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }

        throw new IllegalStateException(
                "Unsupported date value returned by analytics query: "
                        + (value == null ? "null" : value.getClass().getName())
        );
    }

    private EmailStatus convertToEmailStatus(Object value) {

        if (value instanceof EmailStatus status) {
            return status;
        }

        if (value instanceof String status) {
            return EmailStatus.valueOf(status);
        }

        throw new IllegalStateException(
                "Unsupported email status returned by analytics query: "
                        + value
        );
    }


}
