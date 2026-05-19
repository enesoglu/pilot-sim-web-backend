package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.entity.Flight;
import com.pilot.sim.entity.FlightAnalysis;
import com.pilot.sim.entity.User;
import com.pilot.sim.mapper.ScenarioMapper;
import com.pilot.sim.repository.FlightRepository;
import com.pilot.sim.repository.ScenarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScenarioServiceTest {

    @Mock ScenarioRepository scenarioRepository;
    @Mock ScenarioMapper scenarioMapper;
    @Mock FlightRepository flightRepository;

    ScenarioService service;

    @BeforeEach
    void setUp() {
        service = new ScenarioService(
                scenarioRepository,
                scenarioMapper,
                flightRepository,
                new ObjectMapper()
        );
    }

    @Test
    void getScenarioStats_usesV2PerformanceScore() {
        when(flightRepository.findByScenarioId(5L)).thenReturn(List.of(
                flight(1L, "Pilot A", analysisWithPerformanceScore(80.0)),
                flight(2L, "Pilot B", analysisWithPerformanceScore(60.0)),
                flight(3L, "Pilot C", null)
        ));

        var stats = service.getScenarioStats(5L);

        assertThat(stats.getAttemptCount()).isEqualTo(3L);
        assertThat(stats.getAvgCpi()).isEqualTo(70.0);
        assertThat(stats.getHighestCpi()).isEqualTo(80.0);
        assertThat(stats.getLowestCpi()).isEqualTo(60.0);
    }

    @Test
    void getScenarioLeaderboard_sortsByV2ScoreAndFallsBackToLegacyCpi() {
        when(flightRepository.findByScenarioId(6L)).thenReturn(List.of(
                flight(1L, "Pilot A", analysisWithPerformanceScore(66.0)),
                flight(2L, "Pilot B", analysisWithLegacyCpi(91.0f)),
                flight(3L, "Pilot C", analysisWithPerformanceScore(72.0))
        ));

        var leaderboard = service.getScenarioLeaderboard(6L);

        assertThat(leaderboard).hasSize(3);
        assertThat(leaderboard.get(0).getPilotName()).isEqualTo("Pilot B");
        assertThat(leaderboard.get(0).getCpi()).isEqualTo(91.0);
        assertThat(leaderboard.get(1).getPilotName()).isEqualTo("Pilot C");
        assertThat(leaderboard.get(1).getCpi()).isEqualTo(72.0);
        assertThat(leaderboard.get(2).getPilotName()).isEqualTo("Pilot A");
        assertThat(leaderboard.get(2).getCpi()).isEqualTo(66.0);
    }

    private Flight flight(Long id, String pilotName, FlightAnalysis analysis) {
        return Flight.builder()
                .id(id)
                .user(User.builder().id(id).fullName(pilotName).build())
                .createdAt(LocalDateTime.of(2026, 5, 19, 12, 0))
                .analysis(analysis)
                .build();
    }

    private FlightAnalysis analysisWithPerformanceScore(double score) {
        return FlightAnalysis.builder()
                .performanceJson("{\"score\":" + score + "}")
                .build();
    }

    private FlightAnalysis analysisWithLegacyCpi(Float cpi) {
        return FlightAnalysis.builder()
                .cpi(cpi)
                .build();
    }
}
