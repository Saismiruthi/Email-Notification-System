package com.growfin.email.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "dlq_replay_audits")
@Getter
@Setter
@NoArgsConstructor
public class DlqReplayAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dead_letter_id", nullable = false)
    private Long deadLetterId;

    @Column(name = "email_id", nullable = false)
    private Long emailId;

    @Column(name = "requested_by", length = 150)
    private String requestedBy;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(nullable = false, length = 30)
    private String outcome;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "outbox_event_id")
    private Long outboxEventId;
}
