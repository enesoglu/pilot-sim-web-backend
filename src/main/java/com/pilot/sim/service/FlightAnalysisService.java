package com.pilot.sim.service;

import com.pilot.sim.dto.fastapi.EpochResult;
import com.pilot.sim.dto.fastapi.ProcessFlightResponse;
import com.pilot.sim.entity.*;
import com.pilot.sim.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;


@Slf4j
@Service
@RequiredArgsConstructor
public class FlightAnalysisService {

    private final FlightRepository              flightRepository;
    private final FlightAnalysisRepository      flightAnalysisRepository;
    private final FlightEpochRepository         flightEpochRepository;
    private final FlightProcessingJobRepository processingJobRepository;
    private final FastApiClient                 fastApiClient;

    @Async
    public void analyzeAsync(Long flightId, byte[] fileBytes, String filename, String crewId, Long jobId) {
        FlightProcessingJob job = processingJobRepository.findById(jobId).orElseThrow();
        job.setStatus("RUNNING");
        processingJobRepository.save(job);

        try {
            Flight flight = flightRepository.findById(flightId).orElseThrow();

            log.info("Calling FastAPI for flight {} crew {} file={} size={}",
                    flightId, crewId, filename, fileBytes.length);

            // FastAPI'ye gönder
            ProcessFlightResponse result = fastApiClient.processFlightFile(fileBytes, filename, crewId, flightId);

            // Save results transactionally
            saveAnalysisResults(flight, job, result);

        } catch (Exception ex) {
            log.error("Flight {} analysis FAILED: {}", flightId, ex.getMessage(), ex);

            processingJobRepository.findById(jobId).ifPresent(j -> {
                j.setStatus("FAILED");
                j.setErrorMessage(ex.getMessage());
                j.setCompletedAt(LocalDateTime.now());
                processingJobRepository.save(j);
            });

            flightRepository.findById(flightId).ifPresent(f -> {
                f.setStatus("FAILED");
                flightRepository.save(f);
            });
        }
    }

    protected void saveAnalysisResults(Flight flight, FlightProcessingJob job, ProcessFlightResponse result) {
        // FlightAnalysis kaydet
        var summary = result.getSummary();
        FlightAnalysis analysis = FlightAnalysis.builder()
                .flight(flight)
                .processedAt(LocalDateTime.now())
                .modelVersion("loco-v5-stress-v1")
                .avgCognitiveLoadPct(summary.getAvgCognitiveLoadPct())
                .peakStressPct(summary.getPeakStressPct())
                .highStressDurationPct(summary.getHighStressDurationPct())
                .highLoadDurationPct(summary.getHighLoadDurationPct())
                .stressThreshold(summary.getStressThreshold())
                .loadThreshold(summary.getLoadThreshold())
                .totalEpochs(summary.getTotalEpochs())
                .stressModelOk(summary.getStressModelOk() != null ? summary.getStressModelOk() : true)
                .loadModelOk(summary.getLoadModelOk()   != null ? summary.getLoadModelOk()   : true)
                .build();
        flightAnalysisRepository.save(analysis);

        // Per-epoch kaydet
        List<FlightEpoch> epochs = result.getEpochs().stream()
                .map(e -> buildEpochEntity(e, flight))
                .toList();
        flightEpochRepository.saveAll(epochs);

        flight.setStatus("COMPLETED");
        flightRepository.save(flight);

        job.setStatus("COMPLETED");
        job.setCompletedAt(LocalDateTime.now());
        processingJobRepository.save(job);

        log.info("Flight {} analysis COMPLETED. {} epochs saved.", flight.getId(), epochs.size());
    }

    private FlightEpoch buildEpochEntity(EpochResult e, Flight flight) {
        return FlightEpoch.builder()
                .flight(flight)
                .epochIndex(e.getEpochIdx())
                .stressProbability(e.getStressProba())
                .loadProbability(e.getLoadProba())
                // Z-skor sensör verileri — grafikte fizyolojik satırları doldurmak için
                .beatsPerMinAnchoredZ(e.getHrZ())
                .hrVarAnchoredZ(e.getHrvZ())
                .pupilDAvgAnchoredZ(e.getPupilZ())
                .gazeVarianceAnchoredZ(e.getGazeZ())
                .taskLoadIndexSpecAnchoredZ(e.getTaskLoadZ())
                .engagementIndexSpecAnchoredZ(e.getEngagementZ())
                .build();
    }
}
