package com.growfin.email.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "dead_letter_messages")
@Getter
@Setter
@NoArgsConstructor
public class DeadLetterMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long emailMessageId;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Column(columnDefinition = "TEXT")
    private String failureReason;

    @Column(nullable = false)
    private Integer replayCount = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastReplayedAt;

    @Column(name = "replay_requested_by", length = 150)
    private String replayRequestedBy;

    @Column(name = "replay_requested_at")
    private LocalDateTime replayRequestedAt;

    @Column(name = "replay_outcome", length = 30)
    private String replayOutcome;

    @Column(name = "replay_outbox_event_id")
    private Long replayOutboxEventId;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
