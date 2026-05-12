package com.pilot.sim.service;

import com.pilot.sim.dto.response.FlightAnalysisResponse;
import com.pilot.sim.dto.response.FlightEpochResponse;
import com.pilot.sim.dto.response.FlightResponse;
import com.pilot.sim.entity.*;
import com.pilot.sim.mapper.FlightAnalysisMapper;
import com.pilot.sim.mapper.FlightEpochMapper;
import com.pilot.sim.mapper.FlightMapper;
import com.pilot.sim.repository.*;
import com.pilot.sim.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FlightService {

    private final FlightRepository              flightRepository;
    private final FlightFileRepository          flightFileRepository;
    private final FlightAnalysisRepository      flightAnalysisRepository;
    private final FlightEpochRepository         flightEpochRepository;
    private final FlightProcessingJobRepository processingJobRepository;
    private final ScenarioRepository            scenarioRepository;
    private final UserRepository                userRepository;
    private final FlightAnalysisService         flightAnalysisService;  // async bean
    private final FlightMapper                  flightMapper;
    private final FlightAnalysisMapper          analysisMapper;
    private final FlightEpochMapper             epochMapper;

    /**
     * Upload a flight CSV, create DB records, then kick off async analysis.
     */
    public FlightResponse uploadFlight(Long userId, Long scenarioId, String crewId, MultipartFile file, CustomUserDetails currentUserDetails) {
        User     user     = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        Scenario scenario = scenarioRepository.findById(scenarioId)
                .orElseThrow(() -> new IllegalArgumentException("Scenario not found: " + scenarioId));

        User currentUser = currentUserDetails.user();

        // Role.INSTRUCTOR can upload flights for anyone,
        // Role.PILOT can only create flights for themselves (should return True -> "currentUser.getId() = flight.userId()").
        if(currentUser.getRole() != Role.INSTRUCTOR){
            if (currentUser.getRole() == Role.PILOT && !currentUser.getId().equals(user.getId())) {
                throw new org.springframework.security.access.AccessDeniedException("Pilots can only create flights for themselves.");
            }
        }

        // Save Flight record
        Flight flight = Flight.builder()
                .user(user)
                .scenario(scenario)
                .status("PENDING")
                .build();
        flight = flightRepository.save(flight);

        // Persist uploaded file to disk
        String storagePath = saveFileToDisk(file, flight.getId());
        FlightFile flightFile = FlightFile.builder()
                .flight(flight)
                .fileKind("CSV")
                .storagePath(storagePath)
                .build();
        flightFileRepository.save(flightFile);

        // Create processing job record
        FlightProcessingJob job = FlightProcessingJob.builder()
                .flight(flight)
                .modelVersion("loco-v5-stress-v1")
                .status("QUEUED")
                .startedAt(LocalDateTime.now())
                .build();
        processingJobRepository.save(job);

        // Async'e geçmeden önce byte'ları oku — MultipartFile stream kapanabilir
        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException e) {
            throw new RuntimeException("File read failed", e);
        }
        String originalFilename = file.getOriginalFilename() != null
                ? file.getOriginalFilename() : "flight.csv";

        final Long flightId  = flight.getId();
        final Long jobId     = job.getId();
        final byte[] bytes   = fileBytes;
        final String fname   = originalFilename;

        // Register async call to run AFTER this transaction commits —
        // so the FlightProcessingJob row is visible to the async thread.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                flightAnalysisService.analyzeAsync(flightId, bytes, fname, crewId, jobId);
            }
        });

        return flightMapper.toResponse(flight);
    }

    @Transactional(readOnly = true)
    public List<com.pilot.sim.dto.response.FlightListItemResponse> getFlightsByUser(Long userId) {
        return flightRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(f -> {
                    var analysis = f.getAnalysis();
                    return com.pilot.sim.dto.response.FlightListItemResponse.builder()
                            .id(f.getId())
                            .scenarioId(f.getScenario().getId())
                            .status(f.getStatus())
                            .createdAt(f.getCreatedAt())
                            .peakStressPct(analysis != null ? analysis.getPeakStressPct() : null)
                            .highStressDurationPct(analysis != null ? analysis.getHighStressDurationPct() : null)
                            .avgCognitiveLoadPct(analysis != null ? analysis.getAvgCognitiveLoadPct() : null)
                            .totalEpochs(analysis != null ? analysis.getTotalEpochs() : null)
                            .stressModelOk(analysis != null ? analysis.getStressModelOk() : null)
                            .loadModelOk(analysis != null ? analysis.getLoadModelOk() : null)
                            .build();
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public FlightResponse getFlightById(Long flightId) {
        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found: " + flightId));
        return flightMapper.toResponse(flight);
    }

    @Transactional(readOnly = true)
    public FlightAnalysisResponse getAnalysis(Long flightId) {
        FlightAnalysis analysis = flightAnalysisRepository.findByFlightId(flightId)
                .orElseThrow(() -> new IllegalArgumentException("Analysis not ready for flight " + flightId));
        return analysisMapper.toResponse(analysis);
    }

    @Transactional(readOnly = true)
    public List<FlightEpochResponse> getEpochs(Long flightId) {
        return flightEpochRepository.findByFlightId(flightId)
                .stream()
                .map(epochMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public String getFlightStatus(Long flightId) {
        return flightRepository.findById(flightId)
                .map(Flight::getStatus)
                .orElse("NOT_FOUND");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String saveFileToDisk(MultipartFile file, Long flightId) {
        try {
            Path uploadDir = Paths.get("uploads", "flights", flightId.toString());
            Files.createDirectories(uploadDir);
            String filename = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path target = uploadDir.resolve(filename);
            Files.write(target, file.getBytes());
            return target.toString();
        } catch (IOException e) {
            throw new RuntimeException("File storage failed", e);
        }
    }

}
