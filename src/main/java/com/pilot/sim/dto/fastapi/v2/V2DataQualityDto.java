package com.pilot.sim.dto.fastapi.v2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class V2DataQualityDto {

    @JsonProperty("stress_features_found")
    private Integer stressFeaturesFound;

    @JsonProperty("stress_features_missing")
    private Integer stressFeaturesMissing;

    @JsonProperty("cognitive_features_found")
    private Integer cognitiveFeaturesFound;

    @JsonProperty("cognitive_features_missing")
    private Integer cognitiveFeaturesMissing;

    @JsonProperty("imputed_feature_count")
    private Integer imputedFeatureCount;

    @JsonProperty("imputed_feature_names")
    private List<String> imputedFeatureNames;
}
