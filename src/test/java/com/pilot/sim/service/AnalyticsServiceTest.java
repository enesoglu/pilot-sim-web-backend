package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.entity.Flight;
import com.pilot.sim.entity.FlightAnalysis;
import com.pilot.sim.entity.User;
import com.pilot.sim.repository.FlightAnalysisRepository;
import com.pilot.sim.repository.FlightRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock FlightAnalysisRepository flightAnalysisRepository;
    @Mock FlightRepository flightRepository;

    AnalyticsService service;

    @BeforeEach
    void setUp() {
        service = new AnalyticsService(
                flightAnalysisRepository,
                flightRepository,
                new ObjectMapper()
        );
    }

    @Test
    void getCohortSummary_usesV2PerformanceScoresWithLegacyFallback() {
        when(flightAnalysisRepository.findAll()).thenReturn(List.of(
                analysis(1L, "{\"score\":80.0}", null),
                analysis(2L, "{\"score\":40.0}", null),
                analysis(3L, null, 70.0f)
        ));
        when(flightRepository.countByStatusIn(List.of("PENDING", "PROCESSING"))).thenReturn(2L);

        var summary = service.getCohortSummary();

        assertThat(summary.getAverageCpi()).isEqualTo((80.0 + 40.0 + 70.0) / 3.0);
        assertThat(summary.getPendingFlightLogs()).isEqualTo(2L);
        assertThat(summary.getStudentsAtRisk()).isEqualTo(1L);
        assertThat(summary.getAverageCpiTrend().getValue()).isEqualTo(0.0);
        assertThat(summary.getAverageCpiTrend().getDirection()).isEqualTo("flat");
    }

    private FlightAnalysis analysis(Long userId, String performanceJson, Float legacyCpi) {
        return FlightAnalysis.builder()
                .flight(Flight.builder()
                        .user(User.builder().id(userId).build())
                        .build())
                .performanceJson(performanceJson)
                .cpi(legacyCpi)
                .build();
    }
}
