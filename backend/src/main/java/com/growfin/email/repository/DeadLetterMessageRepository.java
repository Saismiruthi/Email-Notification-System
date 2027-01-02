package com.growfin.email.repository;

import com.growfin.email.entity.DeadLetterMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeadLetterMessageRepository
        extends JpaRepository<DeadLetterMessage, Long> {

    Optional<DeadLetterMessage> findByEmailMessageId(Long emailMessageId);

    List<DeadLetterMessage> findAllByOrderByCreatedAtDesc();

    boolean existsByEmailMessageId(Long emailMessageId);

    @Query(
            value = "SELECT * FROM dead_letter_messages WHERE id = :id FOR UPDATE",
            nativeQuery = true
    )
    Optional<DeadLetterMessage> findByIdForUpdate(@Param("id") Long id);
}
