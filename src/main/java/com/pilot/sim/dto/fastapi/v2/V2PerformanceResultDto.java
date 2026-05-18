package com.pilot.sim.dto.fastapi.v2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class V2PerformanceResultDto {

    private Boolean available;

    @JsonProperty("unavailable_reason")
    private String unavailableReason;

    private Double score;

    private String profile;

    /** IFD feature values used for prediction (present when available=true). */
    private Map<String, Double> features;
}
