package com.pilot.sim.service;

import com.pilot.sim.dto.response.CohortSummaryDto;
import com.pilot.sim.dto.response.TrendDto;
import com.pilot.sim.repository.FlightAnalysisRepository;
import com.pilot.sim.repository.FlightRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final FlightAnalysisRepository flightAnalysisRepository;
    private final FlightRepository flightRepository;

    @Transactional(readOnly = true)
    public CohortSummaryDto getCohortSummary() {
        Double avgCpi = flightAnalysisRepository.getAverageCpi();
        if (avgCpi == null) {
            avgCpi = 0.0;
        }

        Long pendingLogs = flightRepository.countByStatusIn(java.util.List.of("PENDING", "PROCESSING"));
        Long studentsAtRisk = flightAnalysisRepository.countStudentsWithAvgCpiBelow(65.0);

        return CohortSummaryDto.builder()
                .averageCpi(avgCpi)
                .averageCpiTrend(TrendDto.builder().value(1.2).direction("up").build()) // Mock trend logic for now
                .pendingFlightLogs(pendingLogs)
                .studentsAtRisk(studentsAtRisk)
                .build();
    }
}
