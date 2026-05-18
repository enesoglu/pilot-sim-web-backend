package com.pilot.sim.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "flight_epochs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlightEpoch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flight_id", nullable = false)
    private Flight flight;

    private Float crew;
    private Float seat;
    private Float scenario;

    @Column(name = "epoch_index")
    private Integer epochIndex;

    @Column(name = "event_label")
    private Float eventLabel;

    @Column(name = "stress_probability")
    private Float stressProbability;

    @Column(name = "load_probability")
    private Float loadProbability;

    @Column(name = "beats_per_min")
    private Float beatsPerMin;

    @Column(name = "hr_var")
    private Float hrVar;

    @Column(name = "head_heading_avg")
    private Float headHeadingAvg;

    @Column(name = "head_heading_std")
    private Float headHeadingStd;

    @Column(name = "pupil_d_avg")
    private Float pupilDAvg;

    @Column(name = "pupil_d_std")
    private Float pupilDStd;

    @Column(name = "gaze_variance")
    private Float gazeVariance;

    @Column(name = "gaze_vel_avg")
    private Float gazeVelAvg;

    @Column(name = "gaze_vel_std")
    private Float gazeVelStd;

    @Column(name = "taskload_index_spec")
    private Float taskLoadIndexSpec;

    @Column(name = "engagement_index_spec")
    private Float engagementIndexSpec;

    @Column(name = "hr_hrv_ratio")
    private Float hrHrvRatio;

    @Column(name = "taskload_sq")
    private Float taskLoadSq;

    @Column(name = "beats_per_min_anchored_z")
    private Float beatsPerMinAnchoredZ;

    @Column(name = "hr_var_anchored_z")
    private Float hrVarAnchoredZ;

    @Column(name = "gaze_variance_anchored_z")
    private Float gazeVarianceAnchoredZ;

    @Column(name = "gaze_vel_avg_anchored_z")
    private Float gazeVelAvgAnchoredZ;

    @Column(name = "pupild_avg_anchored_z")
    private Float pupilDAvgAnchoredZ;

    @Column(name = "taskload_index_spec_anchored_z")
    private Float taskLoadIndexSpecAnchoredZ;

    @Column(name = "engagement_index_spec_anchored_z")
    private Float engagementIndexSpecAnchoredZ;

    @Column(name = "hr_hrv_ratio_anchored_z")
    private Float hrHrvRatioAnchoredZ;

    @Column(name = "taskload_sq_anchored_z")
    private Float taskLoadSqAnchoredZ;

    @Column(name = "beats_per_min_anchored_lag1_z")
    private Float beatsPerMinAnchoredLag1Z;

    @Column(name = "beats_per_min_anchored_lag2_z")
    private Float beatsPerMinAnchoredLag2Z;

    @Column(name = "beats_per_min_anchored_grad_z")
    private Float beatsPerMinAnchoredGradZ;

    @Column(name = "hr_var_anchored_lag1_z")
    private Float hrVarAnchoredLag1Z;

    @Column(name = "hr_var_anchored_lag2_z")
    private Float hrVarAnchoredLag2Z;

    @Column(name = "hr_var_anchored_grad_z")
    private Float hrVarAnchoredGradZ;

    @Column(name = "gaze_variance_anchored_lag1_z")
    private Float gazeVarianceAnchoredLag1Z;

    @Column(name = "gaze_variance_anchored_lag2_z")
    private Float gazeVarianceAnchoredLag2Z;

    @Column(name = "gaze_variance_anchored_grad_z")
    private Float gazeVarianceAnchoredGradZ;

    @Column(name = "gaze_vel_avg_anchored_lag1_z")
    private Float gazeVelAvgAnchoredLag1Z;

    @Column(name = "gaze_vel_avg_anchored_lag2_z")
    private Float gazeVelAvgAnchoredLag2Z;

    @Column(name = "gaze_vel_avg_anchored_grad_z")
    private Float gazeVelAvgAnchoredGradZ;

    @Column(name = "pupild_avg_anchored_lag1_z")
    private Float pupilDAvgAnchoredLag1Z;

    @Column(name = "pupild_avg_anchored_lag2_z")
    private Float pupilDAvgAnchoredLag2Z;

    @Column(name = "pupild_avg_anchored_grad_z")
    private Float pupilDAvgAnchoredGradZ;

    @Column(name = "taskload_index_spec_anchored_lag1_z")
    private Float taskLoadIndexSpecAnchoredLag1Z;

    @Column(name = "taskload_index_spec_anchored_lag2_z")
    private Float taskLoadIndexSpecAnchoredLag2Z;

    @Column(name = "taskload_index_spec_anchored_grad_z")
    private Float taskLoadIndexSpecAnchoredGradZ;

    @Column(name = "engagement_index_spec_anchored_lag1_z")
    private Float engagementIndexSpecAnchoredLag1Z;

    @Column(name = "engagement_index_spec_anchored_lag2_z")
    private Float engagementIndexSpecAnchoredLag2Z;

    @Column(name = "engagement_index_spec_anchored_grad_z")
    private Float engagementIndexSpecAnchoredGradZ;

    @Column(name = "hr_hrv_ratio_anchored_lag1_z")
    private Float hrHrvRatioAnchoredLag1Z;

    @Column(name = "hr_hrv_ratio_anchored_lag2_z")
    private Float hrHrvRatioAnchoredLag2Z;

    @Column(name = "hr_hrv_ratio_anchored_grad_z")
    private Float hrHrvRatioAnchoredGradZ;

    @Column(name = "taskload_sq_anchored_lag1_z")
    private Float taskLoadSqAnchoredLag1Z;

    @Column(name = "taskload_sq_anchored_lag2_z")
    private Float taskLoadSqAnchoredLag2Z;

    @Column(name = "taskload_sq_anchored_grad_z")
    private Float taskLoadSqAnchoredGradZ;

    /** Serialized JSON array of CognitiveContribution objects from FastAPI V2. Null when cognitive did not run. */
    @Column(name = "cognitive_explanation_json", columnDefinition = "TEXT")
    private String cognitiveExplanationJson;

    /** Serialized JSON array of StressContribution objects from FastAPI V2. Null when stress did not run. */
    @Column(name = "stress_explanation_json", columnDefinition = "TEXT")
    private String stressExplanationJson;
}
