package com.pilot.sim.dto.response;

import lombok.Data;

@Data
public class ScenarioResponse {
    private Long id;
    private String code;
    private String title;
    private String description;
    private String goal;
    private Boolean active;
}
