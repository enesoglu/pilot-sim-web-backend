package com.pilot.sim.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FlightProcessingJobCreateRequest {
    @NotNull(message = "Flight ID cannot be null")
    private Long flightId;

    private String modelVersion;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private String processingLog;
}
