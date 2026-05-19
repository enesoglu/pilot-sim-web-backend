package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.response.CohortSummaryDto;
import com.pilot.sim.dto.response.TrendDto;
import com.pilot.sim.entity.FlightAnalysis;
import com.pilot.sim.repository.FlightAnalysisRepository;
import com.pilot.sim.repository.FlightRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final FlightAnalysisRepository flightAnalysisRepository;
    private final FlightRepository flightRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public CohortSummaryDto getCohortSummary() {
        var analyses = flightAnalysisRepository.findAll();
        var scores = analyses.stream()
                .map(this::extractScore)
                .filter(java.util.Objects::nonNull)
                .toList();

        double avgScore = scores.isEmpty()
                ? 0.0
                : scores.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

        Long pendingLogs = flightRepository.countByStatusIn(java.util.List.of("PENDING", "PROCESSING"));
        Long studentsAtRisk = countStudentsWithAverageScoreBelow(analyses, 65.0);

        return CohortSummaryDto.builder()
                .averageCpi(avgScore)
                .averageCpiTrend(TrendDto.builder().value(0.0).direction("flat").build())
                .pendingFlightLogs(pendingLogs)
                .studentsAtRisk(studentsAtRisk)
                .build();
    }

    private Long countStudentsWithAverageScoreBelow(Iterable<FlightAnalysis> analyses, double threshold) {
        Map<Long, ScoreAccumulator> scoresByUser = new HashMap<>();
        for (FlightAnalysis analysis : analyses) {
            Double score = extractScore(analysis);
            if (score == null || analysis.getFlight() == null || analysis.getFlight().getUser() == null) {
                continue;
            }
            Long userId = analysis.getFlight().getUser().getId();
            scoresByUser.computeIfAbsent(userId, ignored -> new ScoreAccumulator()).add(score);
        }
        return scoresByUser.values().stream()
                .filter(accumulator -> accumulator.average() < threshold)
                .count();
    }

    private Double extractScore(FlightAnalysis analysis) {
        if (analysis == null) {
            return null;
        }
        Double score = extractPerformanceScore(analysis.getPerformanceJson());
        if (score != null) {
            return score;
        }
        Float legacyCpi = analysis.getCpi();
        return legacyCpi != null ? legacyCpi.doubleValue() : null;
    }

    private Double extractPerformanceScore(String performanceJson) {
        if (performanceJson == null || performanceJson.isBlank()) {
            return null;
        }
        try {
            var score = objectMapper.readTree(performanceJson).get("score");
            return (score == null || score.isNull()) ? null : score.asDouble();
        } catch (Exception e) {
            return null;
        }
    }

    private static final class ScoreAccumulator {
        private double total;
        private int count;

        private void add(double score) {
            total += score;
            count++;
        }

        private double average() {
            return count == 0 ? 0.0 : total / count;
        }
    }
}
