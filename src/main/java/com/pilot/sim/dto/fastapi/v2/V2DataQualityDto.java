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

    @JsonProperty("performance_features_found")
    private Integer performanceFeaturesFound;

    @JsonProperty("performance_features_missing")
    private Integer performanceFeaturesMissing;

    @JsonProperty("imputed_feature_count")
    private Integer imputedFeatureCount;

    @JsonProperty("imputed_feature_names")
    private List<String> imputedFeatureNames;

    @JsonProperty("stress_rows")
    private Integer stressRows;

    @JsonProperty("cognitive_rows")
    private Integer cognitiveRows;

    @JsonProperty("performance_rows")
    private Integer performanceRows;

    @JsonProperty("performance_source_rows")
    private Integer performanceSourceRows;

    @JsonProperty("performance_required_nan_cells")
    private Integer performanceRequiredNanCells;

    @JsonProperty("performance_omitted_due_to_nan")
    private Boolean performanceOmittedDueToNan;

    @JsonProperty("timeline_alignment")
    private String timelineAlignment;

    @JsonProperty("package_quality")
    private String packageQuality;
}
