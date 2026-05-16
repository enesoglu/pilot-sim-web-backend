package com.pilot.sim.dto.fastapi.v2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * DTO matching FastAPI V2ProcessResponse shape.
 *
 * FastAPI /v2/process returns this JSON structure. Spring deserializes
 * it here, persists v2 fields into FlightAnalysis, and exposes a subset
 * through frontend-facing response DTOs.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class V2ProcessFlightResponse {

    @JsonProperty("crew_id")
    private String crewId;

    @JsonProperty("input_mode")
    private String inputMode;

    @JsonProperty("model_versions")
    private Map<String, String> modelVersions;

    private V2SummaryDto summary;

    private List<V2EpochResultDto> epochs;

    private V2PerformanceResultDto performance;

    private V2FeedbackResultDto feedback;

    @JsonProperty("processing_warnings")
    private List<String> processingWarnings;

    /** True when the uploaded CSV is a known-replay / model-ready CSV (training data slice). */
    @JsonProperty("known_replay")
    private Boolean knownReplay;
}
