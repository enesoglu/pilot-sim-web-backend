package com.pilot.sim.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response for GET /api/flights/{id}/processing.
 * Consumed by the frontend processing-timeline component (Session 5).
 */
@Data
@Builder
public class ProcessingStatusResponse {
    private Long   jobId;
    private Long   flightId;

    /** Job-level status: QUEUED | RUNNING | COMPLETED | FAILED */
    private String status;
    /** Current processing stage, e.g. RUNNING_STRESS_MODEL. Null if not started. */
    private String stage;
    /** Overall progress percentage [0.0 – 100.0]. */
    private Double progressPct;
    /** Human-readable description of the current step. */
    private String message;
    /** 1-based index of the current step. */
    private Integer currentStep;
    /** Total number of steps expected. */
    private Integer totalSteps;

    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    private String errorMessage;

    /** Accumulated warnings from all stages. */
    private List<String> warnings;

    /** Ordered step timeline — one entry per processing stage. */
    private List<ProcessingStepResponse> steps;
}
