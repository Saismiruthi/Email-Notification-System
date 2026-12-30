package com.growfin.email.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateAuthorizationTest {

    @Test
    void shouldRestrictTemplateManagementToAdminAndAllowUserViewing()
            throws Exception {
        Method create = TemplateController.class.getMethod(
                "createTemplate",
                com.growfin.email.dto.CreateTemplateRequest.class
        );
        Method list = TemplateController.class.getMethod(
                "getAllTemplates"
        );

        assertTrue(create.getAnnotation(PreAuthorize.class).value()
                .contains("ADMIN"));
        assertTrue(list.getAnnotation(PreAuthorize.class).value()
                .contains("USER"));
    }
}
