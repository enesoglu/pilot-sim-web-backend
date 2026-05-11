package com.pilot.sim.service;

import com.pilot.sim.dto.request.ScenarioCreateRequest;
import com.pilot.sim.dto.response.ScenarioResponse;
import com.pilot.sim.entity.Scenario;
import com.pilot.sim.exception.ResourceNotFoundException;
import com.pilot.sim.mapper.ScenarioMapper;
import com.pilot.sim.repository.ScenarioRepository;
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

    public ScenarioResponse createScenario(ScenarioCreateRequest request) {
        Scenario scenario = scenarioMapper.toEntity(request);
        Scenario savedScenario = scenarioRepository.save(scenario);
        return scenarioMapper.toResponse(savedScenario);
    }

    @Transactional(readOnly = true)
    public List<ScenarioResponse> getAllScenarios() {
        return scenarioRepository.findAll().stream()
                .map(scenarioMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ScenarioResponse getScenarioById(Long id) {
        Scenario scenario = scenarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scenario not found with ID: " + id));
        return scenarioMapper.toResponse(scenario);
    }
}
