package com.pilot.sim.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.request.ProcessingProgressRequest;
import com.pilot.sim.dto.response.ProcessingStatusResponse;
import com.pilot.sim.dto.response.ProcessingStepResponse;
import com.pilot.sim.entity.FlightProcessingJob;
import com.pilot.sim.repository.FlightProcessingJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessingStatusService {

    private final FlightProcessingJobRepository jobRepository;
    private final ObjectMapper objectMapper;

    // ── Stage definitions (mirrors FastAPI ProcessingStage enum) ─────────────

    /** Ordered stages shown in the frontend timeline. Excludes QUEUED/COMPLETED/FAILED. */
    private static final List<String> STAGE_ORDER = List.of(
            "VALIDATING_INPUT",
            "PARSING_SOTERIA_FILES",
            "SEGMENTING_EPOCHS",
            "EXTRACTING_STRESS_FEATURES",
            "EXTRACTING_COGNITIVE_FEATURES",
            "EXTRACTING_PERFORMANCE_FEATURES",
            "RUNNING_STRESS_MODEL",
            "RUNNING_COGNITIVE_MODELS",
            "RUNNING_PERFORMANCE_MODEL",
            "CALCULATING_EXPLAINABILITY",
            "GENERATING_FEEDBACK",
            "SAVING_RESULTS"
    );

    private static final Set<String> MODEL_READY_INPUT_MODES = Set.of(
            "legacy_model_ready_csv",
            "model_ready_package"
    );

    private static final Set<String> MODEL_READY_PREPROCESSING_STAGES = Set.of(
            "PARSING_SOTERIA_FILES",
            "SEGMENTING_EPOCHS",
            "EXTRACTING_STRESS_FEATURES",
            "EXTRACTING_COGNITIVE_FEATURES",
            "EXTRACTING_PERFORMANCE_FEATURES"
    );

    private static final Map<String, String> STAGE_LABELS = Map.ofEntries(
            Map.entry("VALIDATING_INPUT",               "Validating input file"),
            Map.entry("PARSING_SOTERIA_FILES",           "Parsing sensor files"),
            Map.entry("SEGMENTING_EPOCHS",               "Segmenting epochs"),
            Map.entry("EXTRACTING_STRESS_FEATURES",      "Extracting stress features"),
            Map.entry("EXTRACTING_COGNITIVE_FEATURES",   "Extracting cognitive features"),
            Map.entry("EXTRACTING_PERFORMANCE_FEATURES", "Extracting performance features"),
            Map.entry("RUNNING_STRESS_MODEL",            "Running stress model"),
            Map.entry("RUNNING_COGNITIVE_MODELS",        "Running cognitive models"),
            Map.entry("RUNNING_PERFORMANCE_MODEL",       "Running performance model"),
            Map.entry("CALCULATING_EXPLAINABILITY",      "Calculating SHAP explanations"),
            Map.entry("GENERATING_FEEDBACK",             "Generating feedback"),
            Map.entry("SAVING_RESULTS",                  "Saving results")
    );

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Returns the processing status for the most recent job of a flight.
     * Called by GET /api/flights/{flightId}/processing.
     */
    @Transactional(readOnly = true)
    public ProcessingStatusResponse getProcessingStatus(Long flightId) {
        FlightProcessingJob job = jobRepository
                .findTopByFlightIdOrderByStartedAtDesc(flightId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No processing job found for flight " + flightId));

        return toResponse(job);
    }

    /**
     * Applies a progress callback payload to an existing job.
     * Called by PATCH /api/internal/processing-jobs/{jobId}/progress.
     */
    @Transactional
    public ProcessingStatusResponse updateProgress(Long jobId, ProcessingProgressRequest req) {
        FlightProcessingJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new NoSuchElementException(
                        "Processing job not found: " + jobId));

        job.setStage(req.getStage());
        if (req.getProgressPct() != null) job.setProgressPct(req.getProgressPct());
        if (req.getMessage()     != null) job.setMessage(req.getMessage());
        if (req.getCurrentStep() != null) job.setCurrentStep(req.getCurrentStep());
        if (req.getTotalSteps()  != null) job.setTotalSteps(req.getTotalSteps());

        // Merge incoming warnings with any already stored
        if (req.getWarnings() != null && !req.getWarnings().isEmpty()) {
            List<String> existing = parseWarnings(job.getWarningsJson());
            List<String> merged   = new ArrayList<>(existing);
            merged.addAll(req.getWarnings());
            job.setWarningsJson(serializeWarnings(merged));
        }

        job.setUpdatedAt(LocalDateTime.now());
        jobRepository.save(job);

        log.debug("Job {} progress: stage={} pct={}", jobId, req.getStage(), req.getProgressPct());
        return toResponse(job);
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private ProcessingStatusResponse toResponse(FlightProcessingJob job) {
        return ProcessingStatusResponse.builder()
                .jobId(job.getId())
                .flightId(job.getFlight().getId())
                .status(job.getStatus())
                .stage(job.getStage())
                .progressPct(job.getProgressPct())
                .message(job.getMessage())
                .currentStep(job.getCurrentStep())
                .totalSteps(job.getTotalSteps())
                .startedAt(job.getStartedAt())
                .completedAt(job.getCompletedAt())
                .updatedAt(job.getUpdatedAt())
                .errorMessage(job.getErrorMessage())
                .warnings(parseWarnings(job.getWarningsJson()))
                .steps(buildSteps(job))
                .build();
    }

    /**
     * Reconstructs the ordered step list from the job's current stage and status.
     *
     * Rules:
     *  QUEUED   → all steps PENDING
     *  RUNNING  → steps before currentStage=COMPLETED, currentStage=RUNNING, rest=PENDING
     *  COMPLETED → all steps COMPLETED (regardless of last known stage)
     *  FAILED   → steps before currentStage=COMPLETED, currentStage=FAILED, rest=SKIPPED
     */
    private List<ProcessingStepResponse> buildSteps(FlightProcessingJob job) {
        String jobStatus    = job.getStatus();
        String currentStage = job.getStage();
        int    currentIdx   = (currentStage != null) ? STAGE_ORDER.indexOf(currentStage) : -1;
        boolean modelReadyInput = isModelReadyInput(job);

        // If truthful final step statuses are persisted, use them directly
        Map<String, String> finalStatuses = parseFinalStepStatuses(job.getFinalStepStatusesJson());

        List<ProcessingStepResponse> steps = new ArrayList<>();
        for (int i = 0; i < STAGE_ORDER.size(); i++) {
            String stage = STAGE_ORDER.get(i);

            String stepStatus;
            String stepMessage  = null;
            double stepProgress = 0.0;

            if (modelReadyInput
                    && !"QUEUED".equals(jobStatus)
                    && MODEL_READY_PREPROCESSING_STAGES.contains(stage)) {
                stepStatus = "SKIPPED";

            } else if ("COMPLETED".equals(jobStatus) && finalStatuses != null) {
                // Use persisted truthful status (may be COMPLETED, SKIPPED, UNAVAILABLE)
                stepStatus  = finalStatuses.getOrDefault(stage, "COMPLETED");
                stepProgress = "COMPLETED".equals(stepStatus) ? 100.0 : 0.0;

            } else if ("COMPLETED".equals(jobStatus)) {
                // Fallback for jobs completed before finalStepStatusesJson was introduced
                stepStatus  = "COMPLETED";
                stepProgress = 100.0;

            } else if ("FAILED".equals(jobStatus)) {
                if (currentIdx >= 0 && i < currentIdx) {
                    // Stage completed before the failure point
                    stepStatus   = "COMPLETED";
                    stepProgress = 100.0;
                } else if (currentIdx >= 0 && i == currentIdx) {
                    // This is the stage that failed
                    stepStatus  = "FAILED";
                    stepMessage = job.getMessage();
                } else if (currentIdx >= 0) {
                    // Stage that was never reached
                    stepStatus = "SKIPPED";
                } else {
                    // Failed before any stage was recorded (job died in setup)
                    stepStatus = "PENDING";
                }

            } else if ("RUNNING".equals(jobStatus)) {
                if (currentIdx >= 0 && i < currentIdx) {
                    // Stage already finished
                    stepStatus   = "COMPLETED";
                    stepProgress = 100.0;
                } else if (currentIdx >= 0 && i == currentIdx) {
                    // Currently active stage
                    stepStatus   = "RUNNING";
                    stepProgress = job.getProgressPct() != null ? job.getProgressPct() : 0.0;
                    stepMessage  = job.getMessage();
                } else {
                    // Future stage — or RUNNING with no stage recorded yet
                    stepStatus = "PENDING";
                }

            } else {
                // QUEUED or unrecognised
                stepStatus = "PENDING";
            }

            steps.add(ProcessingStepResponse.builder()
                    .key(stage)
                    .label(STAGE_LABELS.getOrDefault(stage, stage))
                    .status(stepStatus)
                    .message(stepMessage)
                    .progressPct(stepProgress)
                    .build());
        }
        return steps;
    }

    private boolean isModelReadyInput(FlightProcessingJob job) {
        if (job.getFlight() == null || job.getFlight().getInputMode() == null) {
            return false;
        }
        return MODEL_READY_INPUT_MODES.contains(job.getFlight().getInputMode());
    }

    private Map<String, String> parseFinalStepStatuses(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Could not parse finalStepStatusesJson: {}", e.getMessage());
            return null;
        }
    }

    private List<String> parseWarnings(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Could not parse warningsJson: {}", e.getMessage());
            return List.of();
        }
    }

    private String serializeWarnings(List<String> warnings) {
        try {
            return objectMapper.writeValueAsString(warnings);
        } catch (Exception e) {
            log.warn("Could not serialize warnings: {}", e.getMessage());
            return "[]";
        }
    }
}
