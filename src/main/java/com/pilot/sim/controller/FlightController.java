package com.pilot.sim.controller;

import com.pilot.sim.dto.fastapi.CognitivePredictResponse;
import com.pilot.sim.dto.response.FlightAnalysisResponse;
import com.pilot.sim.dto.response.FlightEpochResponse;
import com.pilot.sim.dto.response.FlightFeedbackResponse;
import com.pilot.sim.dto.response.FlightResponse;
import com.pilot.sim.dto.response.ProcessingStatusResponse;
import com.pilot.sim.entity.Role;
import com.pilot.sim.security.CustomUserDetails;
import com.pilot.sim.service.FastApiClient;
import com.pilot.sim.service.FlightService;
import com.pilot.sim.service.ProcessingStatusService;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/flights")
@RequiredArgsConstructor
public class FlightController {

    private final FlightService           flightService;
    private final FastApiClient           fastApiClient;
    private final ProcessingStatusService processingStatusService;

    /**
     * Upload a flight CSV for analysis.
     * POST /api/flights/upload
     * Content-Type: multipart/form-data
     * Fields: file, userId, scenarioId, crewId
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FlightResponse> upload(
            @RequestPart("file")       MultipartFile file,
            @RequestParam("userId")    Long userId,
            @RequestParam("scenarioId") Long scenarioId,
            @RequestParam("crewId")    String crewId,
            @Parameter(hidden = true) @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        FlightResponse response = flightService.uploadFlight(userId, scenarioId, crewId, file, currentUser);
        return ResponseEntity.accepted().body(response);
    }

    /**
     * GET /api/flights — uçuş listesi.
     * INSTRUCTOR + userId yok → tüm uçuşlar.
     * INSTRUCTOR + userId var → o kullanıcının uçuşları.
     * PILOT → her zaman kendi uçuşları (userId parametresi yok sayılır).
     */
    @GetMapping
    public ResponseEntity<List<com.pilot.sim.dto.response.FlightListItemResponse>> listFlights(
            @RequestParam(required = false) Long userId,
            @Parameter(hidden = true) @AuthenticationPrincipal CustomUserDetails currentUser) {

        var role = currentUser.user().getRole();

        if (role == Role.INSTRUCTOR) {
            if (userId == null) {
                return ResponseEntity.ok(flightService.getAllFlights());
            }
            return ResponseEntity.ok(flightService.getFlightsByUser(userId));
        }

        // PILOT — always own flights
        return ResponseEntity.ok(flightService.getFlightsByUser(currentUser.user().getId()));
    }

    /** GET /api/flights/{id} — uçuş temel bilgileri (scenarioId, status …) */
    @GetMapping("/{id}")
    public ResponseEntity<FlightResponse> getFlight(@PathVariable Long id) {
        return ResponseEntity.ok(flightService.getFlightById(id));
    }

    /** GET /api/flights/{id}/status */
    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, String>> getStatus(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("status", flightService.getFlightStatus(id)));
    }

    /**
     * GET /api/flights/{id}/processing
     *
     * Returns granular processing progress for the most recent job attached to
     * this flight, including an ordered step timeline with per-step statuses.
     * The frontend polls this endpoint while status is QUEUED or RUNNING.
     */
    @GetMapping("/{id}/processing")
    public ResponseEntity<ProcessingStatusResponse> getProcessingStatus(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(processingStatusService.getProcessingStatus(id));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** GET /api/flights/{id}/analysis */
    @GetMapping("/{id}/analysis")
    public ResponseEntity<FlightAnalysisResponse> getAnalysis(@PathVariable Long id) {
        return ResponseEntity.ok(flightService.getAnalysis(id));
    }

    /** GET /api/flights/{id}/epochs */
    @GetMapping("/{id}/epochs")
    public ResponseEntity<List<FlightEpochResponse>> getEpochs(@PathVariable Long id) {
        return ResponseEntity.ok(flightService.getEpochs(id));
    }

    /**
     * GET /api/flights/{id}/feedback
     *
     * Returns persisted v2 feedback and performance results for a flight.
     * Always returns a schema-compatible body: available=false with unavailableReason
     * when feedback was not generated, so the frontend FeedbackTab handles both
     * states without special-casing HTTP status codes.
     *
     * Returns 404 if no analysis record exists yet (flight still processing or failed).
     */
    @GetMapping("/{id}/feedback")
    public ResponseEntity<FlightFeedbackResponse> getFeedback(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(flightService.getFeedback(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * On-demand SHAP explanation for a single epoch.
     * Proxies directly to FastAPI /cognitive/predict.
     *
     * GET /api/flights/cognitive/explain?crewId=c1&epochIdx=42&topN=3
     */
    @GetMapping("/cognitive/explain")
    public ResponseEntity<CognitivePredictResponse> explainEpoch(
            @RequestParam String crewId,
            @RequestParam int    epochIdx,
            @RequestParam(defaultValue = "3") int topN
    ) {
        return ResponseEntity.ok(fastApiClient.getCognitivePrediction(crewId, epochIdx, topN));
    }

    /** POST /api/flights/{id}/video — attach a cockpit video recording to a flight */
    @PostMapping(value = "/{id}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> uploadVideo(
            @PathVariable Long id,
            @RequestPart("video") MultipartFile video
    ) {
        flightService.uploadVideo(id, video);
        return ResponseEntity.ok().build();
    }

    /** GET /api/flights/{id}/video — stream the cockpit video (supports Range requests) */
    @GetMapping("/{id}/video")
    public ResponseEntity<StreamingResponseBody> streamVideo(
            @PathVariable Long id,
            @RequestHeader HttpHeaders headers
    ) {
        return flightService.streamVideo(id, headers);
    }

    /** DELETE /api/flights/{id} — remove flight and all associated files */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFlight(@PathVariable Long id) {
        flightService.deleteFlight(id);
        return ResponseEntity.noContent().build();
    }

    /** GET /api/flights/ml/health — check FastAPI is up */
    @GetMapping("/ml/health")
    public ResponseEntity<Map<String, Boolean>> mlHealth() {
        return ResponseEntity.ok(Map.of("fastapi_healthy", fastApiClient.isHealthy()));
    }
}
