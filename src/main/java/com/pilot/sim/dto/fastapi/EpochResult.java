package com.pilot.sim.dto.fastapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class EpochResult {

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

    // Z-skor sensör değerleri (grafikte fizyolojik satırlar için)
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
}
