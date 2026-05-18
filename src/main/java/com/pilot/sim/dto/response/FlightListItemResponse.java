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
    private Float   cpi;
    private String  cpiClass;
    private Float   peakStressPct;
    private Float   highStressDurationPct;
    private Float   avgCognitiveLoadPct;
    private Integer totalEpochs;
    private Boolean stressModelOk;
    private Boolean loadModelOk;
    /** True when the uploaded file is a known-replay / training-data slice. Null when no analysis. */
    private Boolean knownReplay;
}
