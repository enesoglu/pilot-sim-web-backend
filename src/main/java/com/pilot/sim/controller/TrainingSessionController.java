package com.pilot.sim.controller;

import com.pilot.sim.dto.response.TrainingSessionDto;
import com.pilot.sim.service.TrainingSessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/training-sessions")
@RequiredArgsConstructor
public class TrainingSessionController {

    private final TrainingSessionService trainingSessionService;

    @GetMapping
    public ResponseEntity<List<TrainingSessionDto>> getTrainingSessions() {
        return ResponseEntity.ok(trainingSessionService.getRecentSessions());
    }
}
