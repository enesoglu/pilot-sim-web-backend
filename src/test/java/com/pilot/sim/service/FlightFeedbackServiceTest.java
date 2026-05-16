package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.response.FlightFeedbackResponse;
import com.pilot.sim.entity.FlightAnalysis;
import com.pilot.sim.mapper.*;
import com.pilot.sim.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FlightFeedbackServiceTest {

    @Mock FlightRepository              flightRepository;
    @Mock FlightFileRepository          flightFileRepository;
    @Mock FlightAnalysisRepository      flightAnalysisRepository;
    @Mock FlightEpochRepository         flightEpochRepository;
    @Mock FlightProcessingJobRepository processingJobRepository;
    @Mock ScenarioRepository            scenarioRepository;
    @Mock UserRepository                userRepository;
    @Mock FlightAnalysisService         flightAnalysisService;
    @Mock FlightMapper                  flightMapper;
    @Mock FlightAnalysisMapper          analysisMapper;
    @Mock FlightEpochMapper             epochMapper;

    FlightService service;

    @BeforeEach
    void setUp() {
        service = new FlightService(
                flightRepository,
                flightFileRepository,
                flightAnalysisRepository,
                flightEpochRepository,
                processingJobRepository,
                scenarioRepository,
                userRepository,
                flightAnalysisService,
                flightMapper,
                analysisMapper,
                epochMapper,
                new ObjectMapper()
        );
    }

    // ── getFeedback ───────────────────────────────────────────────────────────

    @Test
    void getFeedback_noAnalysis_throwsIllegalArgument() {
        when(flightAnalysisRepository.findByFlightId(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getFeedback(5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Analysis not ready");
    }

    @Test
    void getFeedback_nullFeedbackJson_returnsUnavailable() {
        FlightAnalysis analysis = new FlightAnalysis();
        analysis.setFeedbackJson(null);
        analysis.setPerformanceJson(null);
        when(flightAnalysisRepository.findByFlightId(1L)).thenReturn(Optional.of(analysis));

        FlightFeedbackResponse result = service.getFeedback(1L);

        assertThat(result.isAvailable()).isFalse();
        assertThat(result.getUnavailableReason()).contains("pre-v2");
    }

    @Test
    void getFeedback_feedbackAvailableFalse_returnsUnavailableWithReason() {
        FlightAnalysis analysis = new FlightAnalysis();
        analysis.setFeedbackJson("{\"available\":false,\"unavailable_reason\":\"Performance score unavailable\"}");
        analysis.setPerformanceJson(null);
        when(flightAnalysisRepository.findByFlightId(2L)).thenReturn(Optional.of(analysis));

        FlightFeedbackResponse result = service.getFeedback(2L);

        assertThat(result.isAvailable()).isFalse();
        assertThat(result.getUnavailableReason()).isEqualTo("Performance score unavailable");
    }

    @Test
    void getFeedback_feedbackAvailable_returnsData() {
        FlightAnalysis analysis = new FlightAnalysis();
        analysis.setFeedbackJson("{\"available\":true,\"data\":{\"profil\":\"Gayretli Pilot\"}}");
        analysis.setPerformanceJson("{\"available\":true,\"score\":0.78,\"profile\":\"Gayretli Pilot\"}");
        when(flightAnalysisRepository.findByFlightId(3L)).thenReturn(Optional.of(analysis));

        FlightFeedbackResponse result = service.getFeedback(3L);

        assertThat(result.isAvailable()).isTrue();
        assertThat(result.getData()).containsKey("profil");
        assertThat(result.getData().get("profil")).isEqualTo("Gayretli Pilot");
    }

    @Test
    void getFeedback_performanceAvailable_populatesPerformanceDto() {
        FlightAnalysis analysis = new FlightAnalysis();
        analysis.setFeedbackJson("{\"available\":true,\"data\":{}}");
        analysis.setPerformanceJson("{\"available\":true,\"score\":0.85,\"profile\":\"Usta Pilot\"}");
        when(flightAnalysisRepository.findByFlightId(4L)).thenReturn(Optional.of(analysis));

        FlightFeedbackResponse result = service.getFeedback(4L);

        assertThat(result.getPerformance()).isNotNull();
        assertThat(result.getPerformance().isAvailable()).isTrue();
        assertThat(result.getPerformance().getScore()).isEqualTo(0.85);
        assertThat(result.getPerformance().getProfile()).isEqualTo("Usta Pilot");
    }

    @Test
    void getFeedback_performanceUnavailable_populatesPerformanceDtoWithFalse() {
        FlightAnalysis analysis = new FlightAnalysis();
        analysis.setFeedbackJson("{\"available\":false,\"unavailable_reason\":\"no perf\"}");
        analysis.setPerformanceJson("{\"available\":false,\"unavailable_reason\":\"IFD columns absent\"}");
        when(flightAnalysisRepository.findByFlightId(6L)).thenReturn(Optional.of(analysis));

        FlightFeedbackResponse result = service.getFeedback(6L);

        assertThat(result.getPerformance()).isNotNull();
        assertThat(result.getPerformance().isAvailable()).isFalse();
        assertThat(result.getPerformance().getUnavailableReason()).contains("IFD");
    }

    @Test
    void getFeedback_corruptJson_returnsUnavailable() {
        FlightAnalysis analysis = new FlightAnalysis();
        analysis.setFeedbackJson("{not-valid-json}");
        analysis.setPerformanceJson(null);
        when(flightAnalysisRepository.findByFlightId(7L)).thenReturn(Optional.of(analysis));

        // Should not throw — graceful degradation
        FlightFeedbackResponse result = service.getFeedback(7L);

        assertThat(result.isAvailable()).isFalse();
    }
}
