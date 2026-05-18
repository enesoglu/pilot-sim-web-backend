package com.pilot.sim.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Body for PATCH /api/internal/processing-jobs/{jobId}/progress.
 * Sent by FastAPI after each major ML stage completes.
 * Field names mirror the Python v2_schemas.ProgressCallbackPayload.
 */
@Data
public class ProcessingProgressRequest {

    /** ProcessingStage value, e.g. RUNNING_STRESS_MODEL. */
    @NotBlank
    private String stage;

    @DecimalMin("0.0")
    @DecimalMax("100.0")
    private Double progressPct;

    /** Human-readable description of what is happening. */
    private String message;

    private Integer currentStep;
    private Integer totalSteps;

    /** Accumulated warnings from this and prior stages. */
    private List<String> warnings = new ArrayList<>();
}
