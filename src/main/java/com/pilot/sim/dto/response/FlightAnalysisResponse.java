package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class FlightAnalysisResponse {
    private Long id;
    private Long flightId;
    private LocalDateTime processedAt;
    private String modelVersion;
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

    // ── Canonical V2 score + profile fields (mirror of FlightListItem) ────────
    /** 0..100 flight score from performance_json.score (replaces legacy cpi). */
    private Float   score;
    /** PAAS 4-quadrant pilot profile from feedback_json.data.profil (replaces legacy cpiClass). */
    private String  profile;
    /** 5-level performance band from performance_json.profile. */
    private String  performanceLevel;

    // ── V2 extended metadata (Session 23 / contract-cleanup) ─────────────────
    /** model_versions map from FastAPI: {"stress":"loco-v16","cognitive":"loco-v5",...} */
    private Map<String, String> modelVersions;
    /** Feature-count data quality report from FastAPI v2 data_quality field. */
    private Map<String, Object> dataQuality;
    /** Processing warnings accumulated during the run (e.g. crew fallback notices). */
    private List<String> processingWarnings;
}
