package com.pilot.sim.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FlightAnalysisCreateRequest {
    @NotNull(message = "Flight ID cannot be null")
    private Long flightId;

    private LocalDateTime processedAt;
    private String modelVersion;
    private Float cpi;
    private String cpiClass;
    private Float peakStressPct;
    private Float highStressDurationPct;
    private Float avgCognitiveLoadPct;
    private Integer totalEpochs;
    private Integer eventCount;
    private Float dataQualityEeg;
    private Float dataQualityEcg;
    private Float dataQualityEye;
    private Float tlxScore;
    private Float sartScore;
    private Float rpsaScore;
    private Float ersScore;
    private Float seScore;
    private Float avResScore;
}
