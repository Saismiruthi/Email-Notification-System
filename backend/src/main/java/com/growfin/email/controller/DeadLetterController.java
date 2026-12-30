
package com.growfin.email.controller;

import com.growfin.email.dto.DeadLetterResponse;
import com.growfin.email.service.DeadLetterService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dlq")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class DeadLetterController {

    private final DeadLetterService deadLetterService;

    @GetMapping
    public ResponseEntity<List<DeadLetterResponse>> getAllDeadLetters() {
        return ResponseEntity.ok(
                deadLetterService.getAllDeadLetters()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeadLetterResponse> getDeadLetterById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                deadLetterService.getDeadLetterById(id)
        );
    }

    @PostMapping("/{id}/replay")
    public ResponseEntity<DeadLetterResponse> replayDeadLetter(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                deadLetterService.replayDeadLetter(id)
        );
    }
}
