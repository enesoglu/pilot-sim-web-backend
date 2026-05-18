package com.pilot.sim.service;

import com.pilot.sim.dto.request.ScenarioCreateRequest;
import com.pilot.sim.dto.response.ScenarioResponse;
import com.pilot.sim.entity.Scenario;
import com.pilot.sim.exception.ResourceNotFoundException;
import com.pilot.sim.mapper.ScenarioMapper;
import com.pilot.sim.repository.ScenarioRepository;
import com.pilot.sim.repository.FlightRepository;
import com.pilot.sim.entity.Flight;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ScenarioService {

    private final ScenarioRepository scenarioRepository;
    private final ScenarioMapper scenarioMapper;
    private final FlightRepository flightRepository;

    public ScenarioResponse createScenario(ScenarioCreateRequest request) {
        Scenario scenario = scenarioMapper.toEntity(request);
        if (scenario.getActive() == null) {
            scenario.setActive(true);
        }
        Scenario savedScenario = scenarioRepository.save(scenario);
        return scenarioMapper.toResponse(savedScenario);
    }

    @Transactional(readOnly = true)
    public List<ScenarioResponse> getAllScenarios() {
        return scenarioRepository.findAllByOrderByIdAsc().stream()
                .map(scenarioMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ScenarioResponse getScenarioById(Long id) {
        Scenario scenario = scenarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scenario not found with ID: " + id));
        return scenarioMapper.toResponse(scenario);
    }

    @Transactional(readOnly = true)
    public com.pilot.sim.dto.response.ScenarioStatsDto getScenarioStats(Long id) {
        List<Flight> flights = flightRepository.findByScenarioId(id);
        
        long attemptCount = flights.size();
        if (attemptCount == 0) {
            return com.pilot.sim.dto.response.ScenarioStatsDto.builder().attemptCount(0L).avgCpi(0.0).highestCpi(0.0).lowestCpi(0.0).build();
        }

        java.util.DoubleSummaryStatistics stats = flights.stream()
                .filter(f -> f.getAnalysis() != null && f.getAnalysis().getCpi() != null)
                .mapToDouble(f -> f.getAnalysis().getCpi())
                .summaryStatistics();

        if (stats.getCount() == 0) {
            return com.pilot.sim.dto.response.ScenarioStatsDto.builder().attemptCount(attemptCount).avgCpi(0.0).highestCpi(0.0).lowestCpi(0.0).build();
        }

        return com.pilot.sim.dto.response.ScenarioStatsDto.builder()
                .attemptCount(attemptCount)
                .avgCpi(stats.getAverage())
                .highestCpi(stats.getMax())
                .lowestCpi(stats.getMin())
                .build();
    }

    @Transactional(readOnly = true)
    public List<com.pilot.sim.dto.response.LeaderboardEntryDto> getScenarioLeaderboard(Long id) {
        List<Flight> flights = flightRepository.findByScenarioId(id);

        return flights.stream()
                .filter(f -> f.getAnalysis() != null && f.getAnalysis().getCpi() != null)
                .sorted((f1, f2) -> Double.compare(f2.getAnalysis().getCpi(), f1.getAnalysis().getCpi()))
                .limit(10)
                .map(f -> com.pilot.sim.dto.response.LeaderboardEntryDto.builder()
                        .pilotId(f.getUser().getId())
                        .pilotName(f.getUser().getFullName())
                        .cpi(f.getAnalysis().getCpi().doubleValue())
                        .flightId(f.getId())
                        .completedAt(f.getCreatedAt() != null ? f.getCreatedAt().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE) : "")
                        .build())
                .collect(Collectors.toList());
    }
}
