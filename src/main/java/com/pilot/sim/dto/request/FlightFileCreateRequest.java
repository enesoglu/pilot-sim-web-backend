package com.pilot.sim.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FlightFileCreateRequest {
    @NotNull(message = "Flight ID cannot be null")
    private Long flightId;

    private String fileKind;
    private String storagePath;
}
