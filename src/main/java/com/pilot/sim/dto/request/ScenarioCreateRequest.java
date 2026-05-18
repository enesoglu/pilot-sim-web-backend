package com.pilot.sim.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ScenarioCreateRequest {
    @NotBlank(message = "Scenario code cannot be blank")
    private String code;

    @NotBlank(message = "Title cannot be blank")
    private String title;

    private String description;
    private String goal;
    private Boolean active = true;
}
