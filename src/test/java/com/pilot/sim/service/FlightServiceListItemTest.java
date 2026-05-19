package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.response.FlightEpochResponse;
import com.pilot.sim.dto.response.FlightListItemResponse;
import com.pilot.sim.entity.Flight;
import com.pilot.sim.entity.FlightAnalysis;
import com.pilot.sim.entity.FlightEpoch;
import com.pilot.sim.entity.Scenario;
import com.pilot.sim.entity.User;
import com.pilot.sim.mapper.FlightAnalysisMapper;
import com.pilot.sim.mapper.FlightEpochMapper;
import com.pilot.sim.mapper.FlightMapper;
import com.pilot.sim.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies that FlightService.toListItem correctly propagates knownReplay from
 * FlightAnalysis to FlightListItemResponse.
 */
@ExtendWith(MockitoExtension.class)
class FlightServiceListItemTest {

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

    // ── Helpers ───────────────────────────────────────────────────────────────

    private User makeUser(long id) {
        return User.builder().id(id).fullName("Test Pilot").email("p@test.com").build();
    }

    private Scenario makeScenario(long id) {
        return Scenario.builder().id(id).code("SC-1").title("Test Scenario").build();
    }

    private Flight makeFlight(long id, User user, Scenario scenario, FlightAnalysis analysis) {
        return Flight.builder()
                .id(id)
                .user(user)
                .scenario(scenario)
                .status("COMPLETED")
                .createdAt(LocalDateTime.now())
                .analysis(analysis)
                .build();
    }

    private FlightAnalysis makeAnalysis(Boolean knownReplay) {
        return FlightAnalysis.builder()
                .id(1L)
                .knownReplay(knownReplay)
                .stressModelOk(true)
                .loadModelOk(false)
                .build();
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    void getFlightsByUser_knownReplayTrue_propagated() {
        User u = makeUser(10L);
        Scenario s = makeScenario(1L);
        Flight f = makeFlight(42L, u, s, makeAnalysis(true));

        when(flightRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(f));

        List<FlightListItemResponse> result = service.getFlightsByUser(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getKnownReplay()).isTrue();
    }

    @Test
    void getFlightsByUser_knownReplayFalse_propagated() {
        User u = makeUser(10L);
        Scenario s = makeScenario(1L);
        Flight f = makeFlight(43L, u, s, makeAnalysis(false));

        when(flightRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(f));

        List<FlightListItemResponse> result = service.getFlightsByUser(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getKnownReplay()).isFalse();
    }

    @Test
    void getFlightsByUser_noAnalysis_knownReplayNull() {
        User u = makeUser(10L);
        Scenario s = makeScenario(1L);
        Flight f = makeFlight(44L, u, s, null);

        when(flightRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(f));

        List<FlightListItemResponse> result = service.getFlightsByUser(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getKnownReplay()).isNull();
    }

    @Test
    void getAllFlights_knownReplayTrue_propagated() {
        User u = makeUser(11L);
        Scenario s = makeScenario(2L);
        Flight f = makeFlight(50L, u, s, makeAnalysis(true));

        when(flightRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(f));

        List<FlightListItemResponse> result = service.getAllFlights();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getKnownReplay()).isTrue();
    }

    @Test
    void getEpochs_readsEpochsInTimelineOrder() {
        FlightEpoch epoch = FlightEpoch.builder().id(1L).epochIndex(2).build();
        FlightEpochResponse response = new FlightEpochResponse();

        when(flightEpochRepository.findByFlightIdOrderByEpochIndexAsc(42L)).thenReturn(List.of(epoch));
        when(epochMapper.toResponse(epoch)).thenReturn(response);

        List<FlightEpochResponse> result = service.getEpochs(42L);

        assertThat(result).containsExactly(response);
        verify(flightEpochRepository).findByFlightIdOrderByEpochIndexAsc(42L);
        verify(flightEpochRepository, never()).findByFlightId(42L);
    }
}
