package com.growfin.email.controller;

import com.growfin.email.dto.CreateTemplateRequest;
import com.growfin.email.dto.TemplateResponse;
import com.growfin.email.dto.TemplatePreviewRequest;
import com.growfin.email.service.TemplateRenderer;
import com.growfin.email.service.TemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;
    private final TemplateRenderer templateRenderer;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TemplateResponse> createTemplate(
            @Valid @RequestBody CreateTemplateRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request));
    }

    @PostMapping("/{id}/preview")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Map<String, String>> previewTemplate(
            @PathVariable Long id,
            @Valid @RequestBody TemplatePreviewRequest request) {

        TemplateResponse template = templateService.getTemplateById(id);

        String renderedSubject = templateRenderer.render(
                template.subject(),
                request.variables()
        );

        String renderedBody = templateRenderer.render(
                template.htmlBody(),
                request.variables()
        );

        return ResponseEntity.ok(Map.of(
                "subject", renderedSubject,
                "htmlBody", renderedBody
        ));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<List<TemplateResponse>> getAllTemplates() {

        return ResponseEntity.ok(templateService.getAllTemplates());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<TemplateResponse> getTemplateById(
            @PathVariable Long id) {

        return ResponseEntity.ok(templateService.getTemplateById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TemplateResponse> updateTemplate(
            @PathVariable Long id,
            @Valid @RequestBody CreateTemplateRequest request) {

        return ResponseEntity.ok(
                templateService.updateTemplate(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteTemplate(
            @PathVariable Long id) {

        templateService.deleteTemplate(id);
        return ResponseEntity.noContent().build();
    }
}