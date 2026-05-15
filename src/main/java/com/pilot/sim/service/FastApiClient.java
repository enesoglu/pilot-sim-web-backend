package com.pilot.sim.service;

import com.pilot.sim.dto.fastapi.CognitivePredictResponse;
import com.pilot.sim.dto.fastapi.ProcessFlightResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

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
     * NOTE — response-shape mismatch: /v2/process returns V2ProcessResponse which
     * has a different JSON structure from ProcessFlightResponse (v1). Deserialising
     * into ProcessFlightResponse here will silently produce a partially-populated
     * object (e.g. no summary.data_quality, no performance, no processing_warnings).
     *
     * Before wiring this method into FlightAnalysisService, add a V2ProcessFlightResponse
     * DTO (or a dedicated mapper) that handles the v2 shape and update
     * saveAnalysisResults() accordingly. Until then, FlightAnalysisService continues
     * to call processFlightFile() (v1 endpoint). See session 3 build-log for details.
     *
     * @param callbackUrl   Full Spring URL FastAPI will PATCH after each stage,
     *                      e.g. http://localhost:8080/api/internal/processing-jobs/{jobId}/progress
     * @param callbackToken Shared secret for X-Internal-Token header.
     */
    public ProcessFlightResponse processFlightFileV2(
            byte[] fileBytes,
            String filename,
            String crewId,
            Long flightId,
            Long jobId,
            String callbackUrl,
            String callbackToken) {

        final String fname = (filename != null && !filename.isEmpty()) ? filename : "upload.csv";

        ByteArrayResource fileResource = new ByteArrayResource(fileBytes) {
            @Override public String getFilename() { return fname; }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file",         fileResource);
        body.add("crew_id",      crewId);
        body.add("flight_id",    String.valueOf(flightId));
        body.add("job_id",       String.valueOf(jobId));
        body.add("input_mode",   "auto");
        if (callbackUrl   != null) body.add("callback_url",   callbackUrl);
        if (callbackToken != null) body.add("callback_token", callbackToken);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

        // NOTE: response DTO mismatch — see Javadoc above before calling this in production.
        ResponseEntity<ProcessFlightResponse> response = restTemplate.postForEntity(
                baseUrl + "/v2/process",
                request,
                ProcessFlightResponse.class
        );

        ProcessFlightResponse result = response.getBody();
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
}
