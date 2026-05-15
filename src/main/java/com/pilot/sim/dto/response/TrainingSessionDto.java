package com.pilot.sim.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrainingSessionDto {
    private String id;
    private String date; // ISO date string YYYY-MM-DD
    private String startTime; // HH:MM
    private String endTime; // HH:MM
    private String scenarioTitle;
    private String pilotName;
    private String aircraft;
}
