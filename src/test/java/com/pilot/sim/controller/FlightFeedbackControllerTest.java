package com.pilot.sim.controller;

import com.pilot.sim.dto.response.FlightFeedbackResponse;
import com.pilot.sim.service.FastApiClient;
import com.pilot.sim.service.FlightService;
import com.pilot.sim.service.ProcessingStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FlightFeedbackControllerTest {

    @Mock FlightService           flightService;
    @Mock FastApiClient           fastApiClient;
    @Mock ProcessingStatusService processingStatusService;

    FlightController controller;

    @BeforeEach
    void setUp() {
        controller = new FlightController(flightService, fastApiClient, processingStatusService);
    }

    // ── GET /api/flights/{id}/feedback ────────────────────────────────────────

    @Test
    void getFeedback_available_returns200() {
        FlightFeedbackResponse resp = FlightFeedbackResponse.builder()
                .available(true)
                .data(Map.of("profil", "Gayretli Pilot"))
                .build();
        when(flightService.getFeedback(42L)).thenReturn(resp);

        ResponseEntity<FlightFeedbackResponse> result = controller.getFeedback(42L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().isAvailable()).isTrue();
        assertThat(result.getBody().getData()).containsKey("profil");
    }

    @Test
    void getFeedback_unavailable_returns200WithAvailableFalse() {
        FlightFeedbackResponse resp = FlightFeedbackResponse.builder()
                .available(false)
                .unavailableReason("Performance score unavailable: Required IFD columns absent")
                .build();
        when(flightService.getFeedback(99L)).thenReturn(resp);

        ResponseEntity<FlightFeedbackResponse> result = controller.getFeedback(99L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().isAvailable()).isFalse();
        assertThat(result.getBody().getUnavailableReason()).contains("IFD");
    }

    @Test
    void getFeedback_noAnalysis_returns404() {
        when(flightService.getFeedback(7L))
                .thenThrow(new IllegalArgumentException("Analysis not ready for flight 7"));

        ResponseEntity<FlightFeedbackResponse> result = controller.getFeedback(7L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getFeedback_withPerformance_returnsPerformanceDto() {
        FlightFeedbackResponse.PerformanceDto perf = FlightFeedbackResponse.PerformanceDto.builder()
                .available(true)
                .score(0.78)
                .profile("Gayretli Pilot")
                .build();
        FlightFeedbackResponse resp = FlightFeedbackResponse.builder()
                .available(true)
                .data(Map.of("profil", "Gayretli Pilot"))
                .performance(perf)
                .build();
        when(flightService.getFeedback(1L)).thenReturn(resp);

        ResponseEntity<FlightFeedbackResponse> result = controller.getFeedback(1L);

        assertThat(result.getBody().getPerformance()).isNotNull();
        assertThat(result.getBody().getPerformance().isAvailable()).isTrue();
        assertThat(result.getBody().getPerformance().getScore()).isEqualTo(0.78);
    }

    @Test
    void getFeedback_unavailablePerformance_returnsPerformanceDtoWithFalse() {
        FlightFeedbackResponse.PerformanceDto perf = FlightFeedbackResponse.PerformanceDto.builder()
                .available(false)
                .unavailableReason("Required IFD columns absent from uploaded CSV")
                .build();
        FlightFeedbackResponse resp = FlightFeedbackResponse.builder()
                .available(false)
                .unavailableReason("Performance unavailable")
                .performance(perf)
                .build();
        when(flightService.getFeedback(2L)).thenReturn(resp);

        ResponseEntity<FlightFeedbackResponse> result = controller.getFeedback(2L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().getPerformance().isAvailable()).isFalse();
        assertThat(result.getBody().getPerformance().getUnavailableReason()).contains("IFD");
    }
}
