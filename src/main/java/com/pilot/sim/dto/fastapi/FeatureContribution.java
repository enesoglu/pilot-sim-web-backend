package com.pilot.sim.dto.fastapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class FeatureContribution {

    @JsonProperty("ozellik")
    private String ozellik;

    @JsonProperty("ham_ad")
    private String hamAd;

    @JsonProperty("etki_skoru")
    private Float etkiSkoru;

    @JsonProperty("yon")
    private String yon;

    @JsonProperty("yuzde")
    private Float yuzde;
}
