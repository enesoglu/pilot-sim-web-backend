package com.pilot.sim.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaderboardEntryDto {
    private Long pilotId;
    private String pilotName;
    private Double cpi;
    private Long flightId;
    private String completedAt; // ISO date YYYY-MM-DD
}
