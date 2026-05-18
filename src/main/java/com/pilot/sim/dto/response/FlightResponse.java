package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FlightResponse {
    private Long id;
    private Long userId;
    private Long scenarioId;
    private Integer durationSeconds;
    private String status;
    private LocalDateTime createdAt;
    private String crewId;
    private String inputMode;
}
