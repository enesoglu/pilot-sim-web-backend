package com.pilot.sim.dto.fastapi.v2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class V2SummaryDto {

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

    @JsonProperty("actual_crew_id_used")
    private String actualCrewIdUsed;

    @JsonProperty("crew_id_fallback")
    private Boolean crewIdFallback;

    @JsonProperty("data_quality")
    private V2DataQualityDto dataQuality;

    @JsonProperty("processing_warnings")
    private List<String> processingWarnings;
}
