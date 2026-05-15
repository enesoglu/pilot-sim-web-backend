package com.pilot.sim.service;

import com.pilot.sim.dto.response.TrainingSessionDto;
import com.pilot.sim.entity.Flight;
import com.pilot.sim.repository.FlightRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrainingSessionService {

    private final FlightRepository flightRepository;

    @Transactional(readOnly = true)
    public List<TrainingSessionDto> getRecentSessions() {
        List<Flight> flights = flightRepository.findAllByOrderByCreatedAtDesc();

        return flights.stream().limit(20).map(f -> {
            String date = f.getCreatedAt() != null ? f.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE) : "";
            String startTime = f.getCreatedAt() != null ? f.getCreatedAt().format(DateTimeFormatter.ofPattern("HH:mm")) : "";
            
            String endTime = "";
            if (f.getCreatedAt() != null && f.getDurationSeconds() != null) {
                endTime = f.getCreatedAt().plusSeconds(f.getDurationSeconds()).format(DateTimeFormatter.ofPattern("HH:mm"));
            }

            return TrainingSessionDto.builder()
                    .id(f.getId().toString())
                    .date(date)
                    .startTime(startTime)
                    .endTime(endTime)
                    .scenarioTitle(f.getScenario() != null ? f.getScenario().getTitle() : "Unknown")
                    .pilotName(f.getUser() != null ? f.getUser().getFullName() : "Unknown")
                    .aircraft("Cessna 172") // Default value as it's not stored in flight
                    .build();
        }).collect(Collectors.toList());
    }
}
