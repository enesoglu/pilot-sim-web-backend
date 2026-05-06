package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FlightProcessingJobResponse {
    private Long id;
    private Long flightId;
    private String modelVersion;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private String processingLog;
}
