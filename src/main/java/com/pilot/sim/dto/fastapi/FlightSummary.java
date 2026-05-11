package com.pilot.sim.dto.fastapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class FlightSummary {

    @JsonProperty("total_epochs")
    private Integer totalEpochs;

    @JsonProperty("avg_cognitive_load_pct")
    private Float avgCognitiveLoadPct;

    @JsonProperty("peak_stress_pct")
    private Float peakStressPct;

    @JsonProperty("high_stress_duration_pct")
    private Float highStressDurationPct;

    @JsonProperty("high_load_duration_pct")
    private Float highLoadDurationPct;

    @JsonProperty("stress_threshold")
    private Float stressThreshold;

    @JsonProperty("load_threshold")
    private Float loadThreshold;

    @JsonProperty("stress_model_ok")
    private Boolean stressModelOk;

    @JsonProperty("load_model_ok")
    private Boolean loadModelOk;
}
