package com.pilot.sim.controller;

import com.pilot.sim.dto.response.ProcessingStatusResponse;
import com.pilot.sim.dto.response.ProcessingStepResponse;
import com.pilot.sim.service.FastApiClient;
import com.pilot.sim.service.FlightService;
import com.pilot.sim.service.ProcessingStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Pure unit tests for the GET /api/flights/{id}/processing endpoint.
 * No Spring context — directly instantiates FlightController.
 * Note: @WebMvcTest is not available in Spring Boot 4.0.6.
 */
@ExtendWith(MockitoExtension.class)
class FlightProcessingStatusControllerTest {

    @Mock FlightService           flightService;
    @Mock FastApiClient           fastApiClient;
    @Mock ProcessingStatusService processingStatusService;

    FlightController controller;

    @BeforeEach
    void setUp() {
        controller = new FlightController(flightService, fastApiClient, processingStatusService);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ProcessingStatusResponse runningResponse() {
        return ProcessingStatusResponse.builder()
                .jobId(5L).flightId(10L).status("RUNNING")
                .stage("RUNNING_STRESS_MODEL").progressPct(45.0)
                .steps(List.of(
                        ProcessingStepResponse.builder()
                                .key("VALIDATING_INPUT").label("Validating input file")
                                .status("COMPLETED").progressPct(100.0).build(),
                        ProcessingStepResponse.builder()
                                .key("RUNNING_STRESS_MODEL").label("Running stress model")
                                .status("RUNNING").progressPct(45.0).build()))
                .warnings(List.of())
                .build();
    }

    private ProcessingStatusResponse queuedResponse() {
        return ProcessingStatusResponse.builder()
                .jobId(5L).flightId(10L).status("QUEUED")
                .steps(List.of(ProcessingStepResponse.builder()
                        .key("VALIDATING_INPUT").label("Validating input file")
                        .status("PENDING").progressPct(0.0).build()))
                .warnings(List.of())
                .build();
    }

    // ── GET /api/flights/{id}/processing ─────────────────────────────────────

    @Test
    void returns200_withRunningJob() {
        when(processingStatusService.getProcessingStatus(10L)).thenReturn(runningResponse());

        ResponseEntity<ProcessingStatusResponse> resp = controller.getProcessingStatus(10L);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getStatus()).isEqualTo("RUNNING");
        assertThat(resp.getBody().getStage()).isEqualTo("RUNNING_STRESS_MODEL");
        assertThat(resp.getBody().getProgressPct()).isEqualTo(45.0);
    }

    @Test
    void returns200_withQueuedJob() {
        when(processingStatusService.getProcessingStatus(10L)).thenReturn(queuedResponse());

        ResponseEntity<ProcessingStatusResponse> resp = controller.getProcessingStatus(10L);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody().getStatus()).isEqualTo("QUEUED");
        assertThat(resp.getBody().getSteps().get(0).getStatus()).isEqualTo("PENDING");
    }

    @Test
    void flightNotFound_returns404() {
        when(processingStatusService.getProcessingStatus(99L))
                .thenThrow(new NoSuchElementException("No processing job found for flight 99"));

        ResponseEntity<ProcessingStatusResponse> resp = controller.getProcessingStatus(99L);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void stepsContainExpectedFields() {
        when(processingStatusService.getProcessingStatus(10L)).thenReturn(runningResponse());

        ResponseEntity<ProcessingStatusResponse> resp = controller.getProcessingStatus(10L);
        List<ProcessingStepResponse> steps = resp.getBody().getSteps();

        assertThat(steps).hasSize(2);
        assertThat(steps.get(0).getKey()).isEqualTo("VALIDATING_INPUT");
        assertThat(steps.get(0).getStatus()).isEqualTo("COMPLETED");
        assertThat(steps.get(1).getKey()).isEqualTo("RUNNING_STRESS_MODEL");
        assertThat(steps.get(1).getStatus()).isEqualTo("RUNNING");
    }

    @Test
    void serviceCalledWithCorrectFlightId() {
        when(processingStatusService.getProcessingStatus(10L)).thenReturn(runningResponse());

        controller.getProcessingStatus(10L);

        verify(processingStatusService).getProcessingStatus(10L);
    }
}
