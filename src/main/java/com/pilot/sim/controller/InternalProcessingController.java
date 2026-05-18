package com.pilot.sim.controller;

import com.pilot.sim.dto.request.ProcessingProgressRequest;
import com.pilot.sim.dto.response.ProcessingStatusResponse;
import com.pilot.sim.service.ProcessingStatusService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.NoSuchElementException;

/**
 * Internal endpoints used by FastAPI for machine-to-machine progress callbacks.
 *
 * Security: requests must include the X-Internal-Token header with the value
 * configured in application.properties (internal.api.token). This path is
 * excluded from JWT authentication in SecurityConfig — it must never be
 * exposed to the public internet.
 *
 * Path: /api/internal/**
 */
@Slf4j
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
public class InternalProcessingController {

    private final ProcessingStatusService processingStatusService;

    @Value("${internal.api.token}")
    private String internalApiToken;

    /**
     * PATCH /api/internal/processing-jobs/{jobId}/progress
     *
     * Called by FastAPI after each ML stage completes. Updates the job's
     * stage, progressPct, message, and warnings so the frontend can poll
     * GET /api/flights/{id}/processing and see live step transitions.
     */
    @PatchMapping("/processing-jobs/{jobId}/progress")
    public ResponseEntity<ProcessingStatusResponse> updateProgress(
            @PathVariable Long jobId,
            @RequestHeader(value = "X-Internal-Token", required = false) String token,
            @Valid @RequestBody ProcessingProgressRequest request
    ) {
        if (!internalApiToken.equals(token)) {
            log.warn("Rejected internal callback for job {}: invalid or missing X-Internal-Token", jobId);
            return ResponseEntity.status(403).build();
        }

        try {
            ProcessingStatusResponse response = processingStatusService.updateProgress(jobId, request);
            return ResponseEntity.ok(response);
        } catch (NoSuchElementException e) {
            log.warn("Progress callback for unknown job {}: {}", jobId, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}
