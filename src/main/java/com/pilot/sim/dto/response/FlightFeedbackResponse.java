package com.pilot.sim.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * Response for GET /api/flights/{id}/feedback.
 *
 * When available=false the data and performance fields are null and
 * unavailableReason explains why (missing IFD features, no baselines, etc.).
 * The frontend FeedbackTab handles both states explicitly.
 */
@Data
@Builder
public class FlightFeedbackResponse {

    private boolean available;

    /** Human-readable explanation when available=false. */
    private String unavailableReason;

    /** Full generate_feedback() output dict when available=true. */
    private Map<String, Object> data;

    private PerformanceDto performance;

    @Data
    @Builder
    public static class PerformanceDto {
        private boolean available;
        /** Serialized as snake_case to match FastAPI naming convention for nested blocks. */
        @JsonProperty("unavailable_reason")
        private String unavailableReason;
        private Double score;
        private String profile;
        private Map<String, Double> features;
    }
}
