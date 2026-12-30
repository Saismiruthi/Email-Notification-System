
package com.growfin.email.controller;

import com.growfin.email.dto.CreateTemplateRequest;
import com.growfin.email.dto.TemplateResponse;
import com.growfin.email.exception.GlobalExceptionHandler;
import com.growfin.email.exception.InvalidStateException;
import com.growfin.email.exception.ResourceNotFoundException;
import com.growfin.email.service.TemplateRenderer;
import com.growfin.email.service.TemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TemplateControllerTest {

    private TemplateService templateService;
    private MockMvc mockMvc;

    private TemplateResponse template;

    @BeforeEach
    void setUp() {
        templateService = mock(TemplateService.class);

        TemplateRenderer templateRenderer = new TemplateRenderer();

        TemplateController controller =
                new TemplateController(templateService, templateRenderer);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        template = new TemplateResponse(
                1L,
                "Welcome",
                "Hello {{name}}",
                "<h1>Welcome {{name}}</h1>",
                null,
                null
        );
    }

    @Test
    void shouldCreateTemplate() throws Exception {
        when(templateService.createTemplate(any(CreateTemplateRequest.class)))
                .thenReturn(template);

        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Welcome",
                                  "subject": "Hello {{name}}",
                                  "htmlBody": "<h1>Welcome {{name}}</h1>"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Welcome"));
    }

    @Test
    void shouldReturnAllTemplates() throws Exception {
        when(templateService.getAllTemplates())
                .thenReturn(List.of(template));

        mockMvc.perform(get("/api/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Welcome"));
    }

    @Test
    void shouldReturnTemplateById() throws Exception {
        when(templateService.getTemplateById(1L))
                .thenReturn(template);

        mockMvc.perform(get("/api/templates/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Welcome"));
    }

    @Test
    void shouldReturnNotFoundForUnknownTemplate() throws Exception {
        when(templateService.getTemplateById(99L))
                .thenThrow(new ResourceNotFoundException(
                        "Template not found with id: 99"));

        mockMvc.perform(get("/api/templates/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/templates/99"));
    }

    @Test
    void shouldUpdateTemplate() throws Exception {
        when(templateService.updateTemplate(
                eq(1L), any(CreateTemplateRequest.class)))
                .thenReturn(template);

        mockMvc.perform(put("/api/templates/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Welcome",
                                  "subject": "Hello {{name}}",
                                  "htmlBody": "<h1>Welcome {{name}}</h1>"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Welcome"));
    }

    @Test
    void shouldDeleteTemplate() throws Exception {
        doNothing().when(templateService).deleteTemplate(1L);

        mockMvc.perform(delete("/api/templates/1"))
                .andExpect(status().isNoContent());

        verify(templateService).deleteTemplate(1L);
    }

    @Test
    void shouldReturnConflictWhenDeletingUsedTemplate()
            throws Exception {
        doThrow(new InvalidStateException(
                "Cannot delete a template that has sent emails"))
                .when(templateService).deleteTemplate(1L);

        mockMvc.perform(delete("/api/templates/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATE"));
    }

    @Test
    void shouldPreviewTemplate() throws Exception {
        when(templateService.getTemplateById(1L))
                .thenReturn(template);

        mockMvc.perform(post("/api/templates/1/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": {
                                    "name": "Saais"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("Hello Saais"))
                .andExpect(jsonPath("$.htmlBody")
                        .value("<h1>Welcome Saais</h1>"));
    }

    @Test
    void shouldReturnBadRequestForMissingPreviewVariables()
            throws Exception {
        when(templateService.getTemplateById(1L))
                .thenReturn(template);

        mockMvc.perform(post("/api/templates/1/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "variables": {}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.path").value("/api/templates/1/preview"));
    }
}
