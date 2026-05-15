package com.pilot.sim.controller;

import com.pilot.sim.dto.response.CohortSummaryDto;
import com.pilot.sim.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/cohort-summary")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public ResponseEntity<CohortSummaryDto> getCohortSummary() {
        return ResponseEntity.ok(analyticsService.getCohortSummary());
    }
}
