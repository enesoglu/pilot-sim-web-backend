package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FlightAnalysisResponse {
    private Long id;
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
    private Float highLoadDurationPct;
    private Float stressThreshold;
    private Float loadThreshold;
    private Boolean stressModelOk;
    private Boolean loadModelOk;
    private boolean hasVideo;

    // ── V2 metadata (Session 17) ──────────────────────────────────────────────
    private String  inputMode;
    private String  actualCrewIdUsed;
    private Boolean crewIdFallback;
    /** True when the uploaded file is a known-replay / model-ready CSV (training data slice). */
    private Boolean knownReplay;
}
