package com.pilot.sim.dto.response;

import lombok.Data;

@Data
public class FlightFileResponse {
    private Long id;
    private Long flightId;
    private String fileKind;
    private String storagePath;
}
