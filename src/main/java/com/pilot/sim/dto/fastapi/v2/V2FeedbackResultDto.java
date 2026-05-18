package com.pilot.sim.dto.fastapi.v2;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class V2FeedbackResultDto {

    private Boolean available;

    @JsonProperty("unavailable_reason")
    private String unavailableReason;

    /** Full generate_feedback() output dict when available=true. */
    private Map<String, Object> data;
}
