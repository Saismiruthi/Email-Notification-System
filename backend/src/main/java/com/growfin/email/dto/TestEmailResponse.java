package com.growfin.email.dto;

import com.growfin.email.enums.EmailStatus;

public record TestEmailResponse(
        Long id,
        EmailStatus status,
        boolean testEmail
) {
}
