package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.fastapi.v2.*;
import com.pilot.sim.entity.*;
import com.pilot.sim.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FlightAnalysisServiceV2Test {

    @Mock FlightRepository              flightRepository;
    @Mock FlightAnalysisRepository      flightAnalysisRepository;
    @Mock FlightEpochRepository         flightEpochRepository;
    @Mock FlightProcessingJobRepository processingJobRepository;
    @Mock FastApiClient                 fastApiClient;

    FlightAnalysisService service;

    @BeforeEach
    void setUp() {
        service = new FlightAnalysisService(
                flightRepository,
                flightAnalysisRepository,
                flightEpochRepository,
                processingJobRepository,
                fastApiClient,
                new ObjectMapper()
        );
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private V2ProcessFlightResponse buildV2Response(boolean perfAvail, boolean feedAvail) {
        V2DataQualityDto dq = new V2DataQualityDto();
        dq.setStressFeaturesFound(81);
        dq.setStressFeaturesMissing(0);
        dq.setCognitiveFeaturesFound(169);
        dq.setCognitiveFeaturesMissing(0);
        dq.setImputedFeatureCount(0);
        dq.setImputedFeatureNames(List.of());

        V2SummaryDto summary = new V2SummaryDto();
        summary.setTotalEpochs(10);
        summary.setAvgCognitiveLoadPct(0.35f);
        summary.setPeakStressPct(0.72f);
        summary.setHighStressDurationPct(0.40f);
        summary.setHighLoadDurationPct(0.30f);
        summary.setStressThreshold(0.30f);
        summary.setLoadThreshold(0.386f);
        summary.setStressModelOk(true);
        summary.setLoadModelOk(true);
        summary.setActualCrewIdUsed("c1");
        summary.setCrewIdFallback(false);
        summary.setDataQuality(dq);
        summary.setProcessingWarnings(List.of());

        V2EpochResultDto epoch = new V2EpochResultDto();
        epoch.setEpochIdx(0);
        epoch.setStressProba(0.25f);
        epoch.setLoadProba(0.55f);
        epoch.setStressPred(0);
        epoch.setLoadPred(1);
        epoch.setStressLabel("LOW STRESS");
        epoch.setLoadLabel("HIGH LOAD");
        epoch.setProfileState("LOW_STRESS_HIGH_LOAD");
        epoch.setImputedFeatures(List.of());

        V2PerformanceResultDto perf = new V2PerformanceResultDto();
        perf.setAvailable(perfAvail);
        if (perfAvail) {
            perf.setScore(0.78);
            perf.setProfile("Gayretli Pilot");
            perf.setFeatures(Map.of("normal_ap_ratio", 0.95, "normal_lnav_ratio", 0.88));
        } else {
            perf.setUnavailableReason("Required IFD columns absent from uploaded CSV");
        }

        V2FeedbackResultDto feedback = new V2FeedbackResultDto();
        feedback.setAvailable(feedAvail);
        if (feedAvail) {
            feedback.setData(Map.of("profil", "Gayretli Pilot"));
        } else {
            feedback.setUnavailableReason("Performance score unavailable");
        }

        V2ProcessFlightResponse response = new V2ProcessFlightResponse();
        response.setCrewId("c1");
        response.setInputMode("legacy_model_ready_csv");
        response.setModelVersions(Map.of("stress", "xgb-v1", "cognitive", "loco-v5"));
        response.setSummary(summary);
        response.setEpochs(List.of(epoch));
        response.setPerformance(perf);
        response.setFeedback(feedback);
        response.setProcessingWarnings(List.of());
        return response;
    }

    private Flight makeFlightWithJob(Long flightId, Long jobId) {
        Flight flight = new Flight();
        flight.setId(flightId);
        flight.setStatus("PROCESSING");

        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(jobId);
        job.setFlight(flight);
        job.setStatus("RUNNING");

        return flight;
    }

    // ── saveAnalysisResultsV2 ─────────────────────────────────────────────────

    @Test
    void saveAnalysisResultsV2_persistsLegacySummaryFields() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        V2ProcessFlightResponse result = buildV2Response(false, false);

        service.saveAnalysisResultsV2(flight, job, result);

        ArgumentCaptor<FlightAnalysis> captor = ArgumentCaptor.forClass(FlightAnalysis.class);
        verify(flightAnalysisRepository).save(captor.capture());
        FlightAnalysis saved = captor.getValue();

        assertThat(saved.getTotalEpochs()).isEqualTo(10);
        assertThat(saved.getAvgCognitiveLoadPct()).isEqualTo(0.35f);
        assertThat(saved.getPeakStressPct()).isEqualTo(0.72f);
        assertThat(saved.getHighStressDurationPct()).isEqualTo(0.40f);
        assertThat(saved.getStressThreshold()).isEqualTo(0.30f);
        assertThat(saved.getStressModelOk()).isTrue();
        assertThat(saved.getLoadModelOk()).isTrue();
    }

    @Test
    void saveAnalysisResultsV2_persistsV2MetadataFields() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        V2ProcessFlightResponse result = buildV2Response(false, false);

        service.saveAnalysisResultsV2(flight, job, result);

        ArgumentCaptor<FlightAnalysis> captor = ArgumentCaptor.forClass(FlightAnalysis.class);
        verify(flightAnalysisRepository).save(captor.capture());
        FlightAnalysis saved = captor.getValue();

        assertThat(saved.getInputMode()).isEqualTo("legacy_model_ready_csv");
        assertThat(saved.getActualCrewIdUsed()).isEqualTo("c1");
        assertThat(saved.getCrewIdFallback()).isFalse();
        assertThat(saved.getModelVersionsJson()).contains("xgb-v1");
        assertThat(saved.getDataQualityJson()).contains("stress_features_found");
        assertThat(saved.getPerformanceJson()).contains("available");
        assertThat(saved.getFeedbackJson()).contains("available");
    }

    @Test
    void saveAnalysisResultsV2_persitsPerformanceJson_whenAvailable() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        V2ProcessFlightResponse result = buildV2Response(true, false);

        service.saveAnalysisResultsV2(flight, job, result);

        ArgumentCaptor<FlightAnalysis> captor = ArgumentCaptor.forClass(FlightAnalysis.class);
        verify(flightAnalysisRepository).save(captor.capture());
        FlightAnalysis saved = captor.getValue();

        assertThat(saved.getPerformanceJson()).contains("Gayretli Pilot");
        assertThat(saved.getPerformanceJson()).contains("0.78");
    }

    @Test
    void saveAnalysisResultsV2_persistsFeedbackJson_whenAvailable() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        V2ProcessFlightResponse result = buildV2Response(true, true);

        service.saveAnalysisResultsV2(flight, job, result);

        ArgumentCaptor<FlightAnalysis> captor = ArgumentCaptor.forClass(FlightAnalysis.class);
        verify(flightAnalysisRepository).save(captor.capture());
        FlightAnalysis saved = captor.getValue();

        assertThat(saved.getFeedbackJson()).contains("Gayretli Pilot");
    }

    @Test
    void saveAnalysisResultsV2_savesEpochs() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        V2ProcessFlightResponse result = buildV2Response(false, false);

        service.saveAnalysisResultsV2(flight, job, result);

        ArgumentCaptor<List<FlightEpoch>> captor = ArgumentCaptor.forClass(List.class);
        verify(flightEpochRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
    }

    @Test
    void saveAnalysisResultsV2_setsFlightStatusCompleted() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        service.saveAnalysisResultsV2(flight, job, buildV2Response(false, false));

        assertThat(flight.getStatus()).isEqualTo("COMPLETED");
        verify(flightRepository).save(flight);
    }

    @Test
    void saveAnalysisResultsV2_setsJobStatusCompleted() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);
        job.setStatus("RUNNING");

        service.saveAnalysisResultsV2(flight, job, buildV2Response(false, false));

        assertThat(job.getStatus()).isEqualTo("COMPLETED");
        assertThat(job.getProgressPct()).isEqualTo(100.0);
        verify(processingJobRepository).save(job);
    }

    @Test
    void saveAnalysisResultsV2_setsFlightInputMode() {
        Flight flight = makeFlightWithJob(1L, 10L);
        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(10L);

        service.saveAnalysisResultsV2(flight, job, buildV2Response(false, false));

        assertThat(flight.getInputMode()).isEqualTo("legacy_model_ready_csv");
    }
}
