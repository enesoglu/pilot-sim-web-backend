package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.response.ProcessingStatusResponse;
import com.pilot.sim.dto.response.ProcessingStepResponse;
import com.pilot.sim.entity.Flight;
import com.pilot.sim.entity.FlightProcessingJob;
import com.pilot.sim.repository.FlightProcessingJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProcessingStatusServiceTest {

    @Mock
    FlightProcessingJobRepository jobRepository;

    ProcessingStatusService service;

    @BeforeEach
    void setUp() {
        service = new ProcessingStatusService(jobRepository, new ObjectMapper());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private FlightProcessingJob makeJob(String status, String stage) {
        return makeJob(status, stage, null);
    }

    private FlightProcessingJob makeJob(String status, String stage, String inputMode) {
        Flight flight = new Flight();
        flight.setId(42L);
        flight.setInputMode(inputMode);

        FlightProcessingJob job = new FlightProcessingJob();
        job.setId(1L);
        job.setFlight(flight);
        job.setStatus(status);
        job.setStage(stage);
        return job;
    }

    private Map<String, String> stepMap(ProcessingStatusResponse r) {
        // key → status
        Map<String, String> m = new java.util.LinkedHashMap<>();
        for (ProcessingStepResponse s : r.getSteps()) {
            m.put(s.getKey(), s.getStatus());
        }
        return m;
    }

    // ── Step reconstruction ───────────────────────────────────────────────────

    @Test
    void steps_whenQueued_allPending() {
        FlightProcessingJob job = makeJob("QUEUED", null);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        ProcessingStatusResponse r = service.getProcessingStatus(42L);

        assertThat(r.getSteps()).hasSize(12);
        assertThat(r.getSteps()).allMatch(s -> "PENDING".equals(s.getStatus()));
        assertThat(r.getSteps()).allMatch(s -> s.getProgressPct() == 0.0);
    }

    @Test
    void steps_whenRunning_firstStage_firstRunningRestPending() {
        FlightProcessingJob job = makeJob("RUNNING", "VALIDATING_INPUT");
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        Map<String, String> statuses = stepMap(service.getProcessingStatus(42L));

        assertThat(statuses.get("VALIDATING_INPUT")).isEqualTo("RUNNING");
        // All subsequent stages should be PENDING
        assertThat(statuses.get("RUNNING_STRESS_MODEL")).isEqualTo("PENDING");
        assertThat(statuses.get("SAVING_RESULTS")).isEqualTo("PENDING");
    }

    @Test
    void steps_whenRunning_middleStage_correctSplit() {
        // RUNNING_STRESS_MODEL is index 6 in the 12-stage list
        FlightProcessingJob job = makeJob("RUNNING", "RUNNING_STRESS_MODEL");
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        List<ProcessingStepResponse> steps = service.getProcessingStatus(42L).getSteps();

        long completed = steps.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count();
        long running   = steps.stream().filter(s -> "RUNNING".equals(s.getStatus())).count();
        long pending   = steps.stream().filter(s -> "PENDING".equals(s.getStatus())).count();

        assertThat(running).isEqualTo(1);
        assertThat(steps.stream()
                .filter(s -> "RUNNING".equals(s.getStatus()))
                .map(ProcessingStepResponse::getKey)
                .findFirst()).contains("RUNNING_STRESS_MODEL");
        assertThat(completed + running + pending).isEqualTo(12);
        assertThat(completed).isGreaterThan(0);
        assertThat(pending).isGreaterThan(0);
    }

    @Test
    void steps_whenRunningModelReady_middleStage_skipsPreprocessingStages() {
        FlightProcessingJob job = makeJob("RUNNING", "RUNNING_STRESS_MODEL", "model_ready_package");
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        Map<String, String> statuses = stepMap(service.getProcessingStatus(42L));

        assertThat(statuses.get("VALIDATING_INPUT")).isEqualTo("COMPLETED");
        assertThat(statuses.get("PARSING_SOTERIA_FILES")).isEqualTo("SKIPPED");
        assertThat(statuses.get("SEGMENTING_EPOCHS")).isEqualTo("SKIPPED");
        assertThat(statuses.get("EXTRACTING_STRESS_FEATURES")).isEqualTo("SKIPPED");
        assertThat(statuses.get("EXTRACTING_COGNITIVE_FEATURES")).isEqualTo("SKIPPED");
        assertThat(statuses.get("EXTRACTING_PERFORMANCE_FEATURES")).isEqualTo("SKIPPED");
        assertThat(statuses.get("RUNNING_STRESS_MODEL")).isEqualTo("RUNNING");
        assertThat(statuses.get("RUNNING_COGNITIVE_MODELS")).isEqualTo("PENDING");
    }

    @Test
    void steps_whenCompleted_allCompleted() {
        FlightProcessingJob job = makeJob("COMPLETED", "SAVING_RESULTS");
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        ProcessingStatusResponse r = service.getProcessingStatus(42L);

        assertThat(r.getSteps()).allMatch(s -> "COMPLETED".equals(s.getStatus()));
        assertThat(r.getSteps()).allMatch(s -> s.getProgressPct() == 100.0);
    }

    @Test
    void steps_whenFailed_currentStageFailed_laterSkipped() {
        FlightProcessingJob job = makeJob("FAILED", "RUNNING_STRESS_MODEL");
        job.setMessage("OOM during stress model");
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        List<ProcessingStepResponse> steps = service.getProcessingStatus(42L).getSteps();

        // Stage RUNNING_STRESS_MODEL should be FAILED
        ProcessingStepResponse failedStep = steps.stream()
                .filter(s -> "RUNNING_STRESS_MODEL".equals(s.getKey()))
                .findFirst().orElseThrow();
        assertThat(failedStep.getStatus()).isEqualTo("FAILED");
        assertThat(failedStep.getMessage()).isEqualTo("OOM during stress model");

        // Stages after RUNNING_STRESS_MODEL should be SKIPPED
        boolean seenFailed = false;
        for (ProcessingStepResponse s : steps) {
            if ("RUNNING_STRESS_MODEL".equals(s.getKey())) {
                seenFailed = true;
                continue;
            }
            if (seenFailed) {
                assertThat(s.getStatus()).isEqualTo("SKIPPED");
            }
        }
    }

    @Test
    void steps_whenFailed_noStage_allPending() {
        // Job failed before any stage was recorded (e.g. died during setup)
        FlightProcessingJob job = makeJob("FAILED", null);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        List<ProcessingStepResponse> steps = service.getProcessingStatus(42L).getSteps();
        // currentIdx = -1 → cannot determine what succeeded, show everything as PENDING
        assertThat(steps).allMatch(s -> "PENDING".equals(s.getStatus()));
    }

    // ── NoSuchElement when no job ─────────────────────────────────────────────

    @Test
    void getProcessingStatus_noJob_throwsNoSuchElement() {
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProcessingStatus(99L))
                .isInstanceOf(NoSuchElementException.class);
    }

    // ── Step labels ───────────────────────────────────────────────────────────

    @Test
    void steps_allHaveNonBlankLabels() {
        FlightProcessingJob job = makeJob("QUEUED", null);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        service.getProcessingStatus(42L).getSteps()
                .forEach(s -> assertThat(s.getLabel()).isNotBlank());
    }

    @Test
    void steps_allHaveExpectedKeys() {
        FlightProcessingJob job = makeJob("QUEUED", null);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        List<String> keys = service.getProcessingStatus(42L).getSteps()
                .stream().map(ProcessingStepResponse::getKey).toList();

        assertThat(keys).containsExactly(
                "VALIDATING_INPUT", "PARSING_SOTERIA_FILES", "SEGMENTING_EPOCHS",
                "EXTRACTING_STRESS_FEATURES", "EXTRACTING_COGNITIVE_FEATURES",
                "EXTRACTING_PERFORMANCE_FEATURES", "RUNNING_STRESS_MODEL",
                "RUNNING_COGNITIVE_MODELS", "RUNNING_PERFORMANCE_MODEL",
                "CALCULATING_EXPLAINABILITY", "GENERATING_FEEDBACK", "SAVING_RESULTS");
    }

    // ── Warnings round-trip ───────────────────────────────────────────────────

    @Test
    void getProcessingStatus_parsesWarningsJson() {
        FlightProcessingJob job = makeJob("RUNNING", "RUNNING_STRESS_MODEL");
        job.setWarningsJson("[\"legacy imputation used\",\"c12 model absent\"]");
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        ProcessingStatusResponse r = service.getProcessingStatus(42L);

        assertThat(r.getWarnings()).containsExactly("legacy imputation used", "c12 model absent");
    }

    @Test
    void getProcessingStatus_nullWarningsJson_returnsEmptyList() {
        FlightProcessingJob job = makeJob("QUEUED", null);
        job.setWarningsJson(null);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        assertThat(service.getProcessingStatus(42L).getWarnings()).isEmpty();
    }

    // ── Session 17: truthful step statuses from finalStepStatusesJson ─────────

    @Test
    void steps_whenCompleted_withFinalStatusJson_usesTruthfulStatuses() {
        FlightProcessingJob job = makeJob("COMPLETED", "SAVING_RESULTS");
        // Simulate: stress ran, cognitive ran, performance skipped, feedback skipped
        job.setFinalStepStatusesJson("""
            {
              "VALIDATING_INPUT": "COMPLETED",
              "PARSING_SOTERIA_FILES": "SKIPPED",
              "SEGMENTING_EPOCHS": "SKIPPED",
              "EXTRACTING_STRESS_FEATURES": "SKIPPED",
              "EXTRACTING_COGNITIVE_FEATURES": "SKIPPED",
              "EXTRACTING_PERFORMANCE_FEATURES": "SKIPPED",
              "RUNNING_STRESS_MODEL": "COMPLETED",
              "RUNNING_COGNITIVE_MODELS": "COMPLETED",
              "RUNNING_PERFORMANCE_MODEL": "SKIPPED",
              "CALCULATING_EXPLAINABILITY": "COMPLETED",
              "GENERATING_FEEDBACK": "SKIPPED",
              "SAVING_RESULTS": "COMPLETED"
            }
            """);

        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        Map<String, String> statuses = stepMap(service.getProcessingStatus(42L));

        assertThat(statuses.get("RUNNING_STRESS_MODEL")).isEqualTo("COMPLETED");
        assertThat(statuses.get("RUNNING_COGNITIVE_MODELS")).isEqualTo("COMPLETED");
        assertThat(statuses.get("RUNNING_PERFORMANCE_MODEL")).isEqualTo("SKIPPED");
        assertThat(statuses.get("GENERATING_FEEDBACK")).isEqualTo("SKIPPED");
        assertThat(statuses.get("SAVING_RESULTS")).isEqualTo("COMPLETED");
        // Preprocessing stages should be SKIPPED for model-ready CSV
        assertThat(statuses.get("PARSING_SOTERIA_FILES")).isEqualTo("SKIPPED");
    }

    @Test
    void steps_whenCompleted_noFinalStatusJson_allCompletedFallback() {
        // Jobs completed before Session 17 (no finalStepStatusesJson) fall back to allCompleted
        FlightProcessingJob job = makeJob("COMPLETED", "SAVING_RESULTS");
        job.setFinalStepStatusesJson(null);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        ProcessingStatusResponse r = service.getProcessingStatus(42L);
        assertThat(r.getSteps()).allMatch(s -> "COMPLETED".equals(s.getStatus()));
    }

    @Test
    void steps_whenCompleted_withStressSkipped_stressModelStepIsSkipped() {
        FlightProcessingJob job = makeJob("COMPLETED", "SAVING_RESULTS");
        job.setFinalStepStatusesJson("""
            {
              "VALIDATING_INPUT": "COMPLETED",
              "PARSING_SOTERIA_FILES": "SKIPPED",
              "SEGMENTING_EPOCHS": "SKIPPED",
              "EXTRACTING_STRESS_FEATURES": "SKIPPED",
              "EXTRACTING_COGNITIVE_FEATURES": "SKIPPED",
              "EXTRACTING_PERFORMANCE_FEATURES": "SKIPPED",
              "RUNNING_STRESS_MODEL": "SKIPPED",
              "RUNNING_COGNITIVE_MODELS": "SKIPPED",
              "RUNNING_PERFORMANCE_MODEL": "SKIPPED",
              "CALCULATING_EXPLAINABILITY": "SKIPPED",
              "GENERATING_FEEDBACK": "SKIPPED",
              "SAVING_RESULTS": "COMPLETED"
            }
            """);
        when(jobRepository.findTopByFlightIdOrderByStartedAtDesc(42L))
                .thenReturn(Optional.of(job));

        Map<String, String> statuses = stepMap(service.getProcessingStatus(42L));
        assertThat(statuses.get("RUNNING_STRESS_MODEL")).isEqualTo("SKIPPED");
        assertThat(statuses.get("SAVING_RESULTS")).isEqualTo("COMPLETED");
    }
}
