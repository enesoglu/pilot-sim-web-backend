package com.pilot.sim.service;

import com.fasterxml.jackson.core.JsonProcessingException;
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

import java.time.LocalDateTime;
import java.util.List;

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
    public void analyzeAsync(Long flightId, byte[] fileBytes, String filename, String crewId, Long jobId) {
        FlightProcessingJob job = processingJobRepository.findById(jobId).orElseThrow();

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
            flightRepository.save(f);
        });

        try {
            Flight flight = flightRepository.findById(flightId).orElseThrow();

            String callbackUrl = publicBaseUrl + "/api/internal/processing-jobs/" + jobId + "/progress";

            log.info("Calling FastAPI v2 for flight {} crew {} file={} size={} callback={}",
                    flightId, crewId, filename, fileBytes.length, callbackUrl);

            V2ProcessFlightResponse result = fastApiClient.processFlightFileV2(
                    fileBytes, filename, crewId, flightId, jobId, callbackUrl, internalApiToken);

            if (result.getSummary() == null) {
                throw new RuntimeException("FastAPI /v2/process returned null summary");
            }

            saveAnalysisResultsV2(flight, job, result);

        } catch (Exception ex) {
            log.error("Flight {} analysis FAILED: {}", flightId, ex.getMessage(), ex);

            processingJobRepository.findById(jobId).ifPresent(j -> {
                j.setStatus("FAILED");
                if (j.getStage() == null) j.setStage("VALIDATING_INPUT");
                j.setMessage("Analysis failed: " + ex.getMessage());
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

        job.setStatus("COMPLETED");
        job.setStage("SAVING_RESULTS");
        job.setProgressPct(100.0);
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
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
                .beatsPerMinAnchoredZ(e.getHrZ())
                .hrVarAnchoredZ(e.getHrvZ())
                .pupilDAvgAnchoredZ(e.getPupilZ())
                .gazeVarianceAnchoredZ(e.getGazeZ())
                .taskLoadIndexSpecAnchoredZ(e.getTaskLoadZ())
                .engagementIndexSpecAnchoredZ(e.getEngagementZ())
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
}
