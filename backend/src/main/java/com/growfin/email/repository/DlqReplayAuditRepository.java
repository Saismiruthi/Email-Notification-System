package com.growfin.email.repository;

import com.growfin.email.entity.DlqReplayAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DlqReplayAuditRepository
        extends JpaRepository<DlqReplayAudit, Long> {
}
