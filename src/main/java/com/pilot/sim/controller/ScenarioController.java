package com.pilot.sim.controller;

import com.pilot.sim.dto.request.ScenarioCreateRequest;
import com.pilot.sim.dto.response.ScenarioResponse;
import com.pilot.sim.service.ScenarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/scenarios")
@RequiredArgsConstructor
public class ScenarioController {

    private final ScenarioService scenarioService;

    @PostMapping
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public ResponseEntity<ScenarioResponse> createScenario(@Valid @RequestBody ScenarioCreateRequest request) {
        ScenarioResponse response = scenarioService.createScenario(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<ScenarioResponse>> getAllScenarios() {
        return ResponseEntity.ok(scenarioService.getAllScenarios());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ScenarioResponse> getScenarioById(@PathVariable Long id) {
        return ResponseEntity.ok(scenarioService.getScenarioById(id));
    }

    @GetMapping("/{id}/stats")
    public ResponseEntity<com.pilot.sim.dto.response.ScenarioStatsDto> getScenarioStats(@PathVariable Long id) {
        return ResponseEntity.ok(scenarioService.getScenarioStats(id));
    }

    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<List<com.pilot.sim.dto.response.LeaderboardEntryDto>> getScenarioLeaderboard(@PathVariable Long id) {
        return ResponseEntity.ok(scenarioService.getScenarioLeaderboard(id));
    }
}
