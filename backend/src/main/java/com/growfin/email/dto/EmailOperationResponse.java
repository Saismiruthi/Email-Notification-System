package com.growfin.email.dto;

import com.growfin.email.enums.EmailStatus;

public record EmailOperationResponse(
        Long emailId,
        EmailStatus status,
        String operation
) {
}
