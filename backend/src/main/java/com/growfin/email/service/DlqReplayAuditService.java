package com.growfin.email.service;

import com.growfin.email.entity.DlqReplayAudit;
import com.growfin.email.repository.DlqReplayAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DlqReplayAuditService {

    private final DlqReplayAuditRepository replayAuditRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(
            Long deadLetterId,
            Long emailId,
            String requestedBy,
            LocalDateTime requestedAt,
            String failureReason,
            Long outboxEventId
    ) {
        DlqReplayAudit audit = new DlqReplayAudit();
        audit.setDeadLetterId(deadLetterId);
        audit.setEmailId(emailId);
        audit.setRequestedBy(requestedBy);
        audit.setRequestedAt(requestedAt);
        audit.setOutcome("FAILED");
        audit.setFailureReason(failureReason);
        audit.setOutboxEventId(outboxEventId);
        replayAuditRepository.save(audit);
    }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(
            Long deadLetterId,
            Long emailId,
            String requestedBy,
            LocalDateTime requestedAt,
            Long outboxEventId
    ) {
        DlqReplayAudit audit = new DlqReplayAudit();

        audit.setDeadLetterId(deadLetterId);
        audit.setEmailId(emailId);
        audit.setRequestedBy(requestedBy);
        audit.setRequestedAt(requestedAt);
        audit.setOutcome("SUCCESS");
        audit.setFailureReason(null);
        audit.setOutboxEventId(outboxEventId);

        replayAuditRepository.save(audit);
    }
}
