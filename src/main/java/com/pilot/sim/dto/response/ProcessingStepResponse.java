package com.pilot.sim.dto.response;

import lombok.Builder;
import lombok.Data;

/**
 * One step in the processing timeline returned by
 * GET /api/flights/{id}/processing.
 *
 * Status values match the FastAPI v2 StepStatus enum:
 *   PENDING | RUNNING | COMPLETED | FAILED | WARNING | SKIPPED
 */
@Data
@Builder
public class ProcessingStepResponse {
    /** ProcessingStage value used as a stable frontend key. */
    private String key;
    /** Human-readable label shown next to the step icon. */
    private String label;
    /** PENDING | RUNNING | COMPLETED | FAILED | WARNING | SKIPPED */
    private String status;
    /** Optional detail message (error text, advisory, etc.). */
    private String message;
    /** Progress within this step [0.0 – 100.0]. */
    private Double progressPct;
}
