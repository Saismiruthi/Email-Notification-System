package com.growfin.email.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailAuthorizationTest {

    @Test
    void shouldProtectEmailOperationsByRole() throws Exception {
        Method send = EmailController.class.getMethod(
                "sendEmail",
                com.growfin.email.dto.SendEmailRequest.class
        );
        Method history = EmailController.class.getMethod(
                "getEmailHistory",
                com.growfin.email.enums.EmailStatus.class,
                String.class,
                java.time.LocalDateTime.class,
                java.time.LocalDateTime.class,
                int.class,
                int.class
        );

        assertTrue(send.getAnnotation(PreAuthorize.class).value()
                .contains("USER"));
        assertTrue(history.getAnnotation(PreAuthorize.class).value()
                .contains("SUPPORT"));
    }
}
