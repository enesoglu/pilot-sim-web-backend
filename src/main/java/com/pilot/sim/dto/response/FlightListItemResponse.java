package com.pilot.sim.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** Uçuş listesi satırı — temel bilgiler + analiz özeti (nullable). */
@Data
@Builder
public class FlightListItemResponse {
    private Long          id;
    private Long          scenarioId;
    private String        status;
    private LocalDateTime createdAt;

    // Analiz özeti (COMPLETED ise dolu, değilse null)
    private Float   peakStressPct;
    private Float   highStressDurationPct;
    private Float   avgCognitiveLoadPct;
    private Integer totalEpochs;
    private Boolean stressModelOk;
    private Boolean loadModelOk;
}
