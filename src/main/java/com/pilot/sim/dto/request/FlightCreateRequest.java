package com.pilot.sim.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FlightCreateRequest {
    @NotNull(message = "User ID cannot be null")
    private Long userId;

    @NotNull(message = "Scenario ID cannot be null")
    private Long scenarioId;

    private Integer durationSeconds;
    private String status;
}
