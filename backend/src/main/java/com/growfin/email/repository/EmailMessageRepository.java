
package com.growfin.email.repository;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmailMessageRepository
        extends JpaRepository<EmailMessage, Long> {

    List<EmailMessage> findTop20ByOrderByCreatedAtDesc();

    boolean existsByTemplateIdAndStatus(Long templateId, EmailStatus status);

    @Query("""
            SELECT e FROM EmailMessage e
            WHERE e.ownerEmail = :ownerEmail
            AND (:status IS NULL OR e.status = :status)
            AND (:recipient IS NULL OR LOWER(e.recipient) LIKE LOWER(CONCAT('%', :recipient, '%')))
            AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
            AND (:toDate IS NULL OR e.createdAt <= :toDate)
            """)
    Page<EmailMessage> searchEmailsForOwner(
            @Param("ownerEmail") String ownerEmail,
            @Param("status") EmailStatus status,
            @Param("recipient") String recipient,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );

    Optional<EmailMessage> findByIdAndOwnerEmail(Long id, String ownerEmail);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EmailMessage e WHERE e.id = :id")
    Optional<EmailMessage> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT e FROM EmailMessage e
            WHERE (:status IS NULL OR e.status = :status)
            AND (:recipient IS NULL OR LOWER(e.recipient) LIKE LOWER(CONCAT('%', :recipient, '%')))
            AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
            AND (:toDate IS NULL OR e.createdAt <= :toDate)
            ORDER BY e.createdAt DESC
            """)
    Page<EmailMessage> searchEmails(
            @Param("status") EmailStatus status,
            @Param("recipient") String recipient,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );
    @Query("""
            SELECT COUNT(e) FROM EmailMessage e
            WHERE e.status = :status
            AND e.sentAt >= :start
            AND e.sentAt < :end
            AND e.sourceType = com.growfin.email.enums.EmailSourceType.NORMAL
            """)
    long countByStatusAndSentAtBetween(
            EmailStatus status,
            LocalDateTime start,
            LocalDateTime end
    );

    @Query("""
            SELECT COUNT(e) FROM EmailMessage e
            WHERE e.status = :status
            AND e.createdAt >= :start
            AND e.createdAt < :end
            AND e.sourceType = com.growfin.email.enums.EmailSourceType.NORMAL
            """)
    long countByStatusAndCreatedAtBetween(
            EmailStatus status,
            LocalDateTime start,
            LocalDateTime end
    );

    @Query("""
            SELECT COUNT(e) FROM EmailMessage e
            WHERE e.status = :status
            AND e.updatedAt >= :start
            AND e.updatedAt < :end
            AND e.sourceType = com.growfin.email.enums.EmailSourceType.NORMAL
            """)
    long countByStatusAndUpdatedAtBetween(
            EmailStatus status,
            LocalDateTime start,
            LocalDateTime end
    );

    @Modifying
    @Transactional
    @Query("""
        UPDATE EmailMessage e
        SET e.status = com.growfin.email.enums.EmailStatus.PROCESSING,
            e.attemptCount = e.attemptCount + 1
        WHERE e.id = :id
        AND e.status = com.growfin.email.enums.EmailStatus.QUEUED
        """)
    int claimEmailForProcessing(@Param("id") Long id);
}
