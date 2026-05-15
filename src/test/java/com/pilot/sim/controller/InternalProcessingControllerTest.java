package com.pilot.sim.controller;

import com.pilot.sim.dto.request.ProcessingProgressRequest;
import com.pilot.sim.dto.response.ProcessingStatusResponse;
import com.pilot.sim.dto.response.ProcessingStepResponse;
import com.pilot.sim.service.ProcessingStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Pure unit tests for InternalProcessingController.
 * No Spring context — directly instantiates the controller via Mockito.
 * Note: @WebMvcTest is not available in Spring Boot 4.0.6.
 */
@ExtendWith(MockitoExtension.class)
class InternalProcessingControllerTest {

    @Mock
    ProcessingStatusService processingStatusService;

    InternalProcessingController controller;

    private static final String VALID_TOKEN = "test-secret-token";

    @BeforeEach
    void setUp() {
        controller = new InternalProcessingController(processingStatusService);
        ReflectionTestUtils.setField(controller, "internalApiToken", VALID_TOKEN);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ProcessingProgressRequest validRequest() {
        ProcessingProgressRequest r = new ProcessingProgressRequest();
        r.setStage("RUNNING_STRESS_MODEL");
        r.setProgressPct(45.0);
        r.setMessage("Running stress model on 100 epochs");
        r.setCurrentStep(7);
        r.setTotalSteps(12);
        return r;
    }

    private ProcessingStatusResponse stubResponse() {
        return ProcessingStatusResponse.builder()
                .jobId(1L).flightId(10L).status("RUNNING")
                .stage("RUNNING_STRESS_MODEL").progressPct(45.0)
                .steps(List.of(ProcessingStepResponse.builder()
                        .key("RUNNING_STRESS_MODEL").label("Running stress model")
                        .status("RUNNING").progressPct(45.0).build()))
                .warnings(List.of())
                .build();
    }

    // ── Token validation ──────────────────────────────────────────────────────

    @Test
    void withValidToken_returns200() {
        when(processingStatusService.updateProgress(eq(1L), any())).thenReturn(stubResponse());

        ResponseEntity<ProcessingStatusResponse> resp =
                controller.updateProgress(1L, VALID_TOKEN, validRequest());

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getStage()).isEqualTo("RUNNING_STRESS_MODEL");
    }

    @Test
    void withInvalidToken_returns403_serviceNotCalled() {
        ResponseEntity<ProcessingStatusResponse> resp =
                controller.updateProgress(1L, "wrong-token", validRequest());

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(processingStatusService);
    }

    @Test
    void withNullToken_returns403_serviceNotCalled() {
        ResponseEntity<ProcessingStatusResponse> resp =
                controller.updateProgress(1L, null, validRequest());

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(processingStatusService);
    }

    @Test
    void withEmptyToken_returns403_serviceNotCalled() {
        ResponseEntity<ProcessingStatusResponse> resp =
                controller.updateProgress(1L, "", validRequest());

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(processingStatusService);
    }

    // ── Not-found handling ────────────────────────────────────────────────────

    @Test
    void jobNotFound_returns404() {
        when(processingStatusService.updateProgress(eq(1L), any()))
                .thenThrow(new NoSuchElementException("Processing job not found: 1"));

        ResponseEntity<ProcessingStatusResponse> resp =
                controller.updateProgress(1L, VALID_TOKEN, validRequest());

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── Response content ──────────────────────────────────────────────────────

    @Test
    void responseBodyContainsSteps() {
        when(processingStatusService.updateProgress(eq(1L), any())).thenReturn(stubResponse());

        ResponseEntity<ProcessingStatusResponse> resp =
                controller.updateProgress(1L, VALID_TOKEN, validRequest());

        assertThat(resp.getBody().getSteps()).hasSize(1);
        assertThat(resp.getBody().getSteps().get(0).getStatus()).isEqualTo("RUNNING");
    }

    @Test
    void serviceIsCalledWithCorrectJobIdAndRequest() {
        when(processingStatusService.updateProgress(eq(1L), any())).thenReturn(stubResponse());
        ProcessingProgressRequest req = validRequest();

        controller.updateProgress(1L, VALID_TOKEN, req);

        verify(processingStatusService).updateProgress(eq(1L), eq(req));
    }
}
