package com.pilot.sim.dto.fastapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class ProcessFlightResponse {

    @JsonProperty("crew_id")
    private String crewId;

    private FlightSummary summary;

    private List<EpochResult> epochs;
}
