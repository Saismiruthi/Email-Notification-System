
package com.growfin.email.analytics.repository;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailSourceType;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface EmailAnalyticsRepository
        extends Repository<EmailMessage, Long> {

    @Query("""
            SELECT e.status, COUNT(e)
            FROM EmailMessage e
            WHERE e.sourceType = :sourceType
            AND e.createdAt >= :start
            AND e.createdAt < :end
            GROUP BY e.status
            """)
    List<Object[]> countEmailsByStatus(
            @Param("sourceType") EmailSourceType sourceType,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query(value = """
            SELECT CAST(e.created_at AS DATE),
                   e.status,
                   COUNT(e.id)
            FROM email_messages e
            WHERE e.source_type = :sourceType
            AND e.created_at >= :start
            AND e.created_at < :end
            GROUP BY CAST(e.created_at AS DATE), e.status
            ORDER BY CAST(e.created_at AS DATE)
            """, nativeQuery = true)
    List<Object[]> findDailyEmailActivity(
            @Param("sourceType") String sourceType,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );
}
