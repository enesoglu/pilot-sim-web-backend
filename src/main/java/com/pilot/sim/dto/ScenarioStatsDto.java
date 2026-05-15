package com.pilot.sim.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScenarioStatsDto {
    private Long attemptCount;
    private Double avgCpi;
    private Double highestCpi;
    private Double lowestCpi;
}
