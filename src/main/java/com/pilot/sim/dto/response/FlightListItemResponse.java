package com.pilot.sim.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** Uçuş listesi satırı — temel bilgiler + analiz özeti (nullable). */
@Data
@Builder
public class FlightListItemResponse {
    private Long          id;
    private Long          userId;
    private String        pilotName;
    private Long          scenarioId;
    private String        status;
    private LocalDateTime createdAt;
    private Integer       durationSeconds;

    // Analiz özeti (COMPLETED ise dolu, değilse null)
    /** Canonical 0-100 flight score from performance_json.score. Replaces legacy cpi. */
    private Float   score;
    /** PAAS pilot profile from feedback_json.data.profil (Usta Pilot / Gayretli Pilot / Gelisme Potansiyeli / Destek Gerektirir). Replaces legacy cpiClass. */
    private String  profile;
    /** Performance level from performance_json.profile (Mukemmel / Iyi / Orta / Dusuk / CokDusuk). Finer-grained than `profile`. */
    private String  performanceLevel;
    private Float   peakStressPct;
    private Float   highStressDurationPct;
    private Float   avgCognitiveLoadPct;
    private Integer totalEpochs;
    private Boolean stressModelOk;
    private Boolean loadModelOk;
    /** True when the uploaded file is a known-replay / training-data slice. Null when no analysis. */
    private Boolean knownReplay;
}
