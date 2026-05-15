package com.pilot.sim.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CohortSummaryDto {
    private Double averageCpi;
    private TrendDto averageCpiTrend;
    private Long pendingFlightLogs;
    private Long studentsAtRisk;
}
