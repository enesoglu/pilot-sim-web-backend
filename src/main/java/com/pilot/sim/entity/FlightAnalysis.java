package com.pilot.sim.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "flight_analyses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlightAnalysis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flight_id", nullable = false, unique = true)
    private Flight flight;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "model_version")
    private String modelVersion;

    private Float cpi;

    @Column(name = "cpi_class")
    private String cpiClass;

    @Column(name = "peak_stress_pct")
    private Float peakStressPct;

    @Column(name = "high_stress_duration_pct")
    private Float highStressDurationPct;

    @Column(name = "avg_cognitive_load_pct")
    private Float avgCognitiveLoadPct;

    @Column(name = "total_epochs")
    private Integer totalEpochs;

    @Column(name = "event_count")
    private Integer eventCount;

    @Column(name = "data_quality_eeg")
    private Float dataQualityEeg;

    @Column(name = "data_quality_ecg")
    private Float dataQualityEcg;

    @Column(name = "data_quality_eye")
    private Float dataQualityEye;

    @Column(name = "tlx_score")
    private Float tlxScore;

    @Column(name = "sart_score")
    private Float sartScore;

    @Column(name = "rpsa_score")
    private Float rpsaScore;

    @Column(name = "ers_score")
    private Float ersScore;

    @Column(name = "se_score")
    private Float seScore;

    @Column(name = "av_res_score")
    private Float avResScore;

    @Column(name = "high_load_duration_pct")
    private Float highLoadDurationPct;

    @Column(name = "stress_threshold")
    private Float stressThreshold;

    @Column(name = "load_threshold")
    private Float loadThreshold;

    @Column(name = "stress_model_ok")
    private Boolean stressModelOk;

    @Column(name = "load_model_ok")
    private Boolean loadModelOk;
}