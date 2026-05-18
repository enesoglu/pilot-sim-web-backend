package com.pilot.sim.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.fastapi.v2.V2EpochResultDto;
import com.pilot.sim.dto.fastapi.v2.V2ProcessFlightResponse;
import com.pilot.sim.entity.*;
import com.pilot.sim.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlightAnalysisService {

    private final FlightRepository              flightRepository;
    private final FlightAnalysisRepository      flightAnalysisRepository;
    private final FlightEpochRepository         flightEpochRepository;
    private final FlightProcessingJobRepository processingJobRepository;
    private final FastApiClient                 fastApiClient;
    private final ObjectMapper                  objectMapper;

    @Value("${app.public-base-url:http://localhost:8080}")
    private String publicBaseUrl;

    @Value("${internal.api.token:change-me-in-production}")
    private String internalApiToken;

    @Async
    public void analyzeAsync(Long flightId, String storagePath, String filename, String crewId, Long jobId) {
        FlightProcessingJob job = processingJobRepository.findById(jobId).orElseThrow();
        String detectedInputMode = detectInputModeForTimeline(filename, storagePath);

        // Set initial progress so the frontend sees RUNNING immediately
        job.setStatus("RUNNING");
        job.setStage("VALIDATING_INPUT");
        job.setProgressPct(5.0);
        job.setMessage("Starting analysis — validating input file");
        job.setCurrentStep(1);
        job.setTotalSteps(12);
        job.setUpdatedAt(LocalDateTime.now());
        processingJobRepository.save(job);

        // Also move Flight to PROCESSING so frontend status polling is accurate
        flightRepository.findById(flightId).ifPresent(f -> {
            f.setStatus("PROCESSING");
            if (detectedInputMode != null) {
                f.setInputMode(detectedInputMode);
            }
            flightRepository.save(f);
        });

        try {
            Flight flight = flightRepository.findById(flightId).orElseThrow();

            String callbackUrl = publicBaseUrl + "/api/internal/processing-jobs/" + jobId + "/progress";

            // Pass the already-saved path directly — FastApiClient streams from disk, no byte[] load
            java.nio.file.Path uploadedPath = java.nio.file.Path.of(storagePath);

            log.info("Calling FastAPI v2 for flight {} crew {} file={} path={} callback={}",
                    flightId, crewId, filename, storagePath, callbackUrl);

            V2ProcessFlightResponse result = fastApiClient.processFlightFileV2(
                    uploadedPath, filename, crewId, flightId, jobId,
                    flight.getScenario() != null ? flight.getScenario().getId() : null,
                    callbackUrl, internalApiToken);

            if (result.getSummary() == null) {
                throw new RuntimeException("FastAPI /v2/process returned null summary");
            }

            saveAnalysisResultsV2(flight, job, result);

        } catch (HttpClientErrorException ex) {
            // Specific handler for FastAPI HTTP errors — parse structured 422 detail
            FastApiErrorInfo errorInfo = parseFastApiError(ex);
            String userMessage = errorInfo != null ? errorInfo.userMessage() : ex.getClass().getSimpleName() + ": " + ex.getMessage();
            log.error("Flight {} FastAPI HTTP error ({}): {}", flightId, ex.getStatusCode(), userMessage);

            processingJobRepository.findById(jobId).ifPresent(j -> {
                j.setStatus("FAILED");
                if (j.getStage() == null) j.setStage("VALIDATING_INPUT");
                j.setMessage(userMessage);
                j.setErrorMessage(userMessage);
                // Surface structured details as human-readable warnings the frontend can display
                if (errorInfo != null) {
                    List<String> warnings = new ArrayList<>();
                    warnings.add("Error code: " + errorInfo.errorCode());
                    Object missing = errorInfo.details() != null ? errorInfo.details().get("missing_artifacts") : null;
                    if (missing instanceof List<?> list && !list.isEmpty()) {
                        warnings.add("Missing " + list.size() + " required artifacts: " + list);
                    }
                    if (!warnings.isEmpty()) j.setWarningsJson(toJson(warnings));
                }
                j.setCompletedAt(LocalDateTime.now());
                j.setUpdatedAt(LocalDateTime.now());
                processingJobRepository.save(j);
            });

            flightRepository.findById(flightId).ifPresent(f -> {
                f.setStatus("FAILED");
                flightRepository.save(f);
            });

        } catch (Exception ex) {
            log.error("Flight {} analysis FAILED: {}", flightId, ex.getMessage(), ex);

            processingJobRepository.findById(jobId).ifPresent(j -> {
                j.setStatus("FAILED");
                if (j.getStage() == null) j.setStage("VALIDATING_INPUT");
                j.setMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage());
                j.setErrorMessage(ex.getMessage());
                j.setCompletedAt(LocalDateTime.now());
                j.setUpdatedAt(LocalDateTime.now());
                processingJobRepository.save(j);
            });

            flightRepository.findById(flightId).ifPresent(f -> {
                f.setStatus("FAILED");
                flightRepository.save(f);
            });
        }
    }

    /** Structured error extracted from a FastAPI HTTP error response. */
    record FastApiErrorInfo(String errorCode, String userMessage, Map<String, Object> details) {}

    /**
     * Parses FastAPI's structured error body from an HTTP client error.
     * FastAPI 422 errors have shape: {"detail": {"error": "...", ...extra_fields}}
     * Returns null if the body is not a recognisable FastAPI error.
     */
    /** Package-private for testing. */
    FastApiErrorInfo parseFastApiError(HttpClientErrorException ex) {
        try {
            String body = ex.getResponseBodyAsString();
            if (body == null || body.isBlank()) return null;

            Map<String, Object> root = objectMapper.readValue(body, new TypeReference<>() {});
            Object detailRaw = root.get("detail");

            if (detailRaw instanceof Map<?, ?> detailMap) {
                String errorCode = String.valueOf(detailMap.get("error"));
                Map<String, Object> details = new LinkedHashMap<>();
                detailMap.forEach((k, v) -> {
                    if (!"error".equals(k)) details.put(String.valueOf(k), v);
                });
                String userMessage = buildUserMessage(errorCode, details);
                return new FastApiErrorInfo(errorCode, userMessage, details);
            } else if (detailRaw instanceof String s) {
                return new FastApiErrorInfo("unknown", "FastAPI: " + s, Map.of());
            }
            return null;
        } catch (Exception parseEx) {
            log.debug("Could not parse FastAPI error body: {}", parseEx.getMessage());
            return null;
        }
    }

    private String buildUserMessage(String errorCode, Map<String, Object> details) {
        return switch (errorCode) {
            case "soteria_preprocessing_unavailable" -> {
                Object missing = details.get("missing_artifacts");
                int count = (missing instanceof List<?> l) ? l.size() : 0;
                yield "SOTERIA preprocessing not available" + (count > 0 ? " — " + count + " artifacts missing" : "");
            }
            case "no_usable_features" -> "No usable features found in uploaded file";
            case "unsupported_input"  -> "Unsupported file format";
            default -> "FastAPI error: " + errorCode;
        };
    }

    protected void saveAnalysisResultsV2(Flight flight, FlightProcessingJob job, V2ProcessFlightResponse result) {
        var summary = result.getSummary();

        FlightAnalysis analysis = FlightAnalysis.builder()
                .flight(flight)
                .processedAt(LocalDateTime.now())
                .modelVersion(modelVersionString(result))
                // Legacy summary fields (compatible with existing analysis response)
                .avgCognitiveLoadPct(summary.getAvgCognitiveLoadPct())
                .peakStressPct(summary.getPeakStressPct())
                .highStressDurationPct(summary.getHighStressDurationPct())
                .highLoadDurationPct(summary.getHighLoadDurationPct())
                .stressThreshold(summary.getStressThreshold())
                .loadThreshold(summary.getLoadThreshold())
                .totalEpochs(summary.getTotalEpochs())
                .stressModelOk(summary.getStressModelOk() != null ? summary.getStressModelOk() : true)
                .loadModelOk(summary.getLoadModelOk()   != null ? summary.getLoadModelOk()   : true)
                // V2 metadata
                .inputMode(result.getInputMode())
                .actualCrewIdUsed(summary.getActualCrewIdUsed())
                .crewIdFallback(summary.getCrewIdFallback() != null ? summary.getCrewIdFallback() : false)
                .modelVersionsJson(toJson(result.getModelVersions()))
                .dataQualityJson(toJson(summary.getDataQuality()))
                .processingWarningsJson(toJson(result.getProcessingWarnings()))
                .performanceJson(toJson(result.getPerformance()))
                .feedbackJson(toJson(result.getFeedback()))
                .knownReplay(result.getKnownReplay())
                .build();
        flightAnalysisRepository.save(analysis);

        // Persist epochs (use v2 epoch DTO)
        List<V2EpochResultDto> epochDtos = result.getEpochs();
        if (epochDtos != null && !epochDtos.isEmpty()) {
            List<FlightEpoch> epochs = epochDtos.stream()
                    .map(e -> buildEpochEntity(e, flight))
                    .toList();
            flightEpochRepository.saveAll(epochs);
        }

        // Update flight inputMode from FastAPI response
        flight.setStatus("COMPLETED");
        if (result.getInputMode() != null) {
            flight.setInputMode(result.getInputMode());
        }
        flightRepository.save(flight);

        // Compute truthful final step statuses from actual analysis results
        boolean stressOk   = Boolean.TRUE.equals(summary.getStressModelOk());
        boolean cogOk      = Boolean.TRUE.equals(summary.getLoadModelOk());
        boolean perfOk     = result.getPerformance() != null && Boolean.TRUE.equals(result.getPerformance().getAvailable());
        boolean feedbackOk = result.getFeedback()    != null && Boolean.TRUE.equals(result.getFeedback().getAvailable());

        Map<String, String> finalSteps = new LinkedHashMap<>();
        finalSteps.put("VALIDATING_INPUT",                "COMPLETED");
        finalSteps.put("PARSING_SOTERIA_FILES",           "SKIPPED");     // model-ready input
        finalSteps.put("SEGMENTING_EPOCHS",               "SKIPPED");
        finalSteps.put("EXTRACTING_STRESS_FEATURES",      "SKIPPED");
        finalSteps.put("EXTRACTING_COGNITIVE_FEATURES",   "SKIPPED");
        finalSteps.put("EXTRACTING_PERFORMANCE_FEATURES", "SKIPPED");
        finalSteps.put("RUNNING_STRESS_MODEL",            stressOk   ? "COMPLETED" : "SKIPPED");
        finalSteps.put("RUNNING_COGNITIVE_MODELS",        cogOk      ? "COMPLETED" : "SKIPPED");
        finalSteps.put("RUNNING_PERFORMANCE_MODEL",       perfOk     ? "COMPLETED" : "SKIPPED");
        finalSteps.put("CALCULATING_EXPLAINABILITY",      (stressOk || cogOk) ? "COMPLETED" : "SKIPPED");
        finalSteps.put("GENERATING_FEEDBACK",             feedbackOk ? "COMPLETED" : "SKIPPED");
        finalSteps.put("SAVING_RESULTS",                  "COMPLETED");

        job.setStatus("COMPLETED");
        job.setStage("SAVING_RESULTS");
        job.setProgressPct(100.0);
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        job.setFinalStepStatusesJson(toJson(finalSteps));
        processingJobRepository.save(job);

        int epochCount = epochDtos != null ? epochDtos.size() : 0;
        log.info("Flight {} analysis COMPLETED (v2). {} epochs saved. inputMode={} performance.available={}",
                flight.getId(), epochCount, result.getInputMode(),
                result.getPerformance() != null && Boolean.TRUE.equals(result.getPerformance().getAvailable()));
    }

    private FlightEpoch buildEpochEntity(V2EpochResultDto e, Flight flight) {
        return FlightEpoch.builder()
                .flight(flight)
                .epochIndex(e.getEpochIdx())
                .stressProbability(e.getStressProba())
                .loadProbability(e.getLoadProba())
                .beatsPerMin(e.getBeatsPerMin())
                .hrVar(e.getHrVar())
                .headHeadingAvg(e.getHeadHeadingAvg())
                .headHeadingStd(e.getHeadHeadingStd())
                .pupilDAvg(e.getPupilDAvg())
                .pupilDStd(e.getPupilDStd())
                .gazeVariance(e.getGazeVariance())
                .gazeVelAvg(e.getGazeVelAvg())
                .gazeVelStd(e.getGazeVelStd())
                .taskLoadIndexSpec(e.getTaskLoadIndexSpec())
                .engagementIndexSpec(e.getEngagementIndexSpec())
                .hrHrvRatio(e.getHrHrvRatio())
                .taskLoadSq(e.getTaskLoadSq())
                .beatsPerMinAnchoredZ(e.getHrZ())
                .hrVarAnchoredZ(e.getHrvZ())
                .pupilDAvgAnchoredZ(e.getPupilZ())
                .gazeVarianceAnchoredZ(e.getGazeZ())
                .taskLoadIndexSpecAnchoredZ(e.getTaskLoadZ())
                .engagementIndexSpecAnchoredZ(e.getEngagementZ())
                .cognitiveExplanationJson(toJson(e.getCognitiveExplanation()))
                .stressExplanationJson(toJson(e.getStressExplanation()))
                .build();
    }

    private String modelVersionString(V2ProcessFlightResponse result) {
        if (result.getModelVersions() == null) return "v2";
        String stress   = result.getModelVersions().getOrDefault("stress",    "unknown");
        String cognitive = result.getModelVersions().getOrDefault("cognitive", "unknown");
        return "stress:" + stress + " cognitive:" + cognitive;
    }

    private String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize v2 field to JSON: {}", e.getMessage());
            return null;
        }
    }

    private String detectInputModeForTimeline(String filename, String storagePath) {
        String lower = filename != null ? filename.toLowerCase(Locale.ROOT) : "";
        if (lower.endsWith(".csv")) {
            return "legacy_model_ready_csv";
        }
        if (!lower.endsWith(".zip")) {
            return null;
        }

        try (ZipFile zip = new ZipFile(Path.of(storagePath).toFile())) {
            return zip.getEntry("manifest.json") != null
                    ? "model_ready_package"
                    : "soteria_processing_zip";
        } catch (Exception e) {
            log.debug("Could not inspect ZIP input mode for timeline: {}", e.getMessage());
            return null;
        }
    }
}
