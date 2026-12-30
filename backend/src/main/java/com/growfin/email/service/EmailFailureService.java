
package com.growfin.email.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmailFailureService {

    private final EmailStateTransitionService stateTransitionService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordFailure(Long emailMessageId, String errorMessage) {
        return stateTransitionService
                .markFailedForRetry(emailMessageId, errorMessage)
                .getRetryCount();
    }
}
