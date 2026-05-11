package com.pilot.sim.dto.fastapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class CognitivePredictResponse {

    @JsonProperty("crew_id")
    private String crewId;

    @JsonProperty("epoch_idx")
    private Integer epochIdx;

    private Integer pred;
    private Float proba;
    private Float threshold;
    private String label;

    @JsonProperty("aciklama")
    private List<FeatureContribution> aciklama;
}
