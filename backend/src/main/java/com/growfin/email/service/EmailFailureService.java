
package com.growfin.email.service;

import com.growfin.email.entity.EmailMessage;
import com.growfin.email.enums.EmailStatus;
import com.growfin.email.repository.EmailMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmailFailureService {

    private final EmailMessageRepository emailMessageRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordFailure(Long emailMessageId, String errorMessage) {

        EmailMessage email = emailMessageRepository
                .findById(emailMessageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Email not found: " + emailMessageId));

        // Keep it QUEUED so the retry worker can claim it.
        email.setStatus(EmailStatus.QUEUED);
        email.setRetryCount(email.getRetryCount() + 1);
        email.setLastError(errorMessage);

        emailMessageRepository.save(email);

        return email.getRetryCount();
    }
}
