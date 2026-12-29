package com.growfin.email.dto;

import com.growfin.email.enums.EmailStatus;

public record SendEmailResponse(
        Long id,
        EmailStatus status
) {
}