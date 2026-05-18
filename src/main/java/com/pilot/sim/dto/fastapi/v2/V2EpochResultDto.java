package com.pilot.sim.dto.fastapi.v2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class V2EpochResultDto {

    @JsonProperty("epoch_idx")
    private Integer epochIdx;

    @JsonProperty("stress_proba")
    private Float stressProba;

    @JsonProperty("load_proba")
    private Float loadProba;

    @JsonProperty("stress_pred")
    private Integer stressPred;

    @JsonProperty("load_pred")
    private Integer loadPred;

    @JsonProperty("stress_label")
    private String stressLabel;

    @JsonProperty("load_label")
    private String loadLabel;

    @JsonProperty("profile_state")
    private String profileState;

    /** Cognitive features that were zero-imputed in legacy mode. Empty in strict mode. */
    @JsonProperty("imputed_features")
    private List<String> imputedFeatures;

    @JsonProperty("beats_per_min")
    private Float beatsPerMin;

    @JsonProperty("hr_var")
    private Float hrVar;

    @JsonProperty("head_heading_avg")
    private Float headHeadingAvg;

    @JsonProperty("head_heading_std")
    private Float headHeadingStd;

    @JsonProperty("pupil_d_avg")
    private Float pupilDAvg;

    @JsonProperty("pupil_d_std")
    private Float pupilDStd;

    @JsonProperty("gaze_variance")
    private Float gazeVariance;

    @JsonProperty("gaze_vel_avg")
    private Float gazeVelAvg;

    @JsonProperty("gaze_vel_std")
    private Float gazeVelStd;

    @JsonProperty("task_load_index_spec")
    private Float taskLoadIndexSpec;

    @JsonProperty("engagement_index_spec")
    private Float engagementIndexSpec;

    @JsonProperty("hr_hrv_ratio")
    private Float hrHrvRatio;

    @JsonProperty("task_load_sq")
    private Float taskLoadSq;

    @JsonProperty("hr_z")
    private Float hrZ;

    @JsonProperty("hrv_z")
    private Float hrvZ;

    @JsonProperty("pupil_z")
    private Float pupilZ;

    @JsonProperty("gaze_z")
    private Float gazeZ;

    @JsonProperty("task_load_z")
    private Float taskLoadZ;

    @JsonProperty("engagement_z")
    private Float engagementZ;

    /** Per-epoch SHAP explanation from uploaded-row cognitive model. Null when cognitive did not run. */
    @JsonProperty("cognitive_explanation")
    private List<Map<String, Object>> cognitiveExplanation;

    /** Per-epoch SHAP explanation from uploaded-row V16 stress model. Null when stress did not run. */
    @JsonProperty("stress_explanation")
    private List<Map<String, Object>> stressExplanation;
}
