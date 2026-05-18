package com.pilot.sim.service;

import com.pilot.sim.dto.fastapi.CognitivePredictResponse;
import com.pilot.sim.dto.fastapi.ProcessFlightResponse;
import com.pilot.sim.dto.fastapi.v2.V2ProcessFlightResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class FastApiClient {

    private final RestClient    restClient;
    private final RestTemplate  restTemplate;
    private final String        baseUrl;

    public FastApiClient(
            RestClient  fastapiRestClient,
            @Qualifier("fastapiRestTemplate") RestTemplate fastapiRestTemplate,
            @Value("${fastapi.url:http://localhost:8001}") String fastapiUrl) {
        this.restClient   = fastapiRestClient;
        this.restTemplate = fastapiRestTemplate;
        this.baseUrl      = fastapiUrl;
    }

    /**
     * CSV byte'larını FastAPI'ye multipart olarak gönder.
     * RestTemplate kullanılır — multipart/form-data için daha güvenilir.
     * Corresponds to: POST /process  (v1 legacy endpoint)
     */
    public ProcessFlightResponse processFlightFile(byte[] fileBytes, String filename, String crewId, Long flightId) {
        final String fname = (filename != null && !filename.isEmpty()) ? filename : "upload.csv";

        ByteArrayResource fileResource = new ByteArrayResource(fileBytes) {
            @Override public String getFilename() { return fname; }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file",      fileResource);
        body.add("crew_id",   crewId);
        body.add("flight_id", String.valueOf(flightId));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

        ResponseEntity<ProcessFlightResponse> response = restTemplate.postForEntity(
                baseUrl + "/process",
                request,
                ProcessFlightResponse.class
        );

        ProcessFlightResponse result = response.getBody();
        if (result == null) {
            throw new RuntimeException("Empty response from FastAPI /process endpoint");
        }
        return result;
    }

    /**
     * Calls POST /v2/process (FastAPI orchestrator).
     *
     * Returns V2ProcessFlightResponse which captures all v2 fields:
     * input_mode, model_versions, summary (with data_quality, actual_crew_id_used,
     * crew_id_fallback), epochs (with imputed_features), performance, feedback,
     * and processing_warnings.
     *
     * @param callbackUrl   Full Spring URL FastAPI will PATCH after each stage,
     *                      e.g. http://localhost:8080/api/internal/processing-jobs/{jobId}/progress
     * @param callbackToken Shared secret for X-Internal-Token header.
     */
    /**
     * V2 variant — accepts a Path to the already-saved file on disk.
     * Uses FileSystemResource so the file is streamed rather than read into memory.
     */
    public V2ProcessFlightResponse processFlightFileV2(
            java.nio.file.Path filePath,
            String filename,
            String crewId,
            Long flightId,
            Long jobId,
            Long scenarioId,
            String callbackUrl,
            String callbackToken) {

        final String fname = (filename != null && !filename.isEmpty()) ? filename : "upload.csv";

        // FileSystemResource streams directly from disk — no byte[] load
        FileSystemResource fileResource = new FileSystemResource(filePath) {
            @Override public String getFilename() { return fname; }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file",         fileResource);
        body.add("crew_id",      crewId);
        body.add("flight_id",    String.valueOf(flightId));
        body.add("job_id",       String.valueOf(jobId));
        body.add("input_mode",   "auto");
        if (scenarioId != null) body.add("scenario_id", String.valueOf(scenarioId));
        if (callbackUrl   != null) body.add("callback_url",   callbackUrl);
        if (callbackToken != null) body.add("callback_token", callbackToken);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

        ResponseEntity<V2ProcessFlightResponse> response = restTemplate.postForEntity(
                baseUrl + "/v2/process",
                request,
                V2ProcessFlightResponse.class
        );

        V2ProcessFlightResponse result = response.getBody();
        if (result == null) {
            throw new RuntimeException("Empty response from FastAPI /v2/process endpoint");
        }
        return result;
    }

    /**
     * Get SHAP explanation for a single epoch.
     * Corresponds to: POST /cognitive/predict
     */
    public CognitivePredictResponse getCognitivePrediction(String crewId, int epochIdx, int topN) {
        var requestBody = new java.util.HashMap<String, Object>();
        requestBody.put("crew_id",   crewId);
        requestBody.put("epoch_idx", epochIdx);
        requestBody.put("top_n",     topN);

        return restClient.post()
                .uri("/cognitive/predict")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(CognitivePredictResponse.class);
    }

    /**
     * Health check — returns true if FastAPI is reachable.
     */
    public boolean isHealthy() {
        try {
            var response = restClient.get()
                    .uri("/health")
                    .retrieve()
                    .body(String.class);
            return response != null;
        } catch (Exception e) {
            log.warn("FastAPI health check failed: {}", e.getMessage());
            return false;
        }
    }

    public Map<String, Object> getHealthDetails() {
        try {
            Map<String, Object> v2Health = restClient.get()
                    .uri("/v2/health")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            Map<String, Object> details = new LinkedHashMap<>();
            details.put("fastapi_healthy", true);
            if (v2Health != null) {
                details.putAll(v2Health);
            }
            details.put("fastapi_healthy", true);
            details.putIfAbsent("loaded_crews", List.of());
            return details;
        } catch (Exception e) {
            log.warn("FastAPI v2 health details failed: {}", e.getMessage());
            return Map.of(
                    "fastapi_healthy", false,
                    "loaded_crews", List.of()
            );
        }
    }
}
