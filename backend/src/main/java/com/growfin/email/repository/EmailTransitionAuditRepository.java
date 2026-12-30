package com.growfin.email.repository;

import com.growfin.email.entity.EmailTransitionAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTransitionAuditRepository
        extends JpaRepository<EmailTransitionAudit, Long> {
}
