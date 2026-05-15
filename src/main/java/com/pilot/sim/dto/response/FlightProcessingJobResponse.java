package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FlightProcessingJobResponse {
    private Long id;
    private Long flightId;
    private String modelVersion;
    private String status;
    // V2 progress fields
    private String stage;
    private Double progressPct;
    private String message;
    private Integer currentStep;
    private Integer totalSteps;
    private LocalDateTime updatedAt;
    // Original fields
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private String processingLog;
}
