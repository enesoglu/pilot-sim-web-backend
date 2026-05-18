package com.pilot.sim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for FastAPI 422 error parsing in FlightAnalysisService.
 */
@ExtendWith(MockitoExtension.class)
class FlightAnalysis422Test {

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

    private HttpClientErrorException makeException(int status, String body) {
        return new HttpClientErrorException(
                HttpStatus.valueOf(status),
                "Error",
                body.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8
        );
    }

    @Test
    void parseFastApiError_soteria422_extractsErrorCodeAndCount() {
        String body = """
                {
                  "detail": {
                    "error": "soteria_preprocessing_unavailable",
                    "missing_artifacts": ["a","b","c","d","e","f","g","h","i"]
                  }
                }
                """;
        var ex = makeException(422, body);

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNotNull();
        assertThat(info.errorCode()).isEqualTo("soteria_preprocessing_unavailable");
        assertThat(info.userMessage()).contains("9 artifacts missing");
        assertThat(info.details()).containsKey("missing_artifacts");
    }

    @Test
    void parseFastApiError_noUsableFeatures_returnsCorrectMessage() {
        String body = """
                {
                  "detail": {
                    "error": "no_usable_features",
                    "stress_missing_sample": ["col1","col2"]
                  }
                }
                """;
        var ex = makeException(422, body);

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNotNull();
        assertThat(info.errorCode()).isEqualTo("no_usable_features");
        assertThat(info.userMessage()).contains("No usable features");
    }

    @Test
    void parseFastApiError_unsupportedInput_returnsCorrectMessage() {
        String body = """
                {"detail": {"error": "unsupported_input"}}
                """;
        var ex = makeException(422, body);

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNotNull();
        assertThat(info.errorCode()).isEqualTo("unsupported_input");
        assertThat(info.userMessage()).contains("Unsupported file format");
    }

    @Test
    void parseFastApiError_stringDetail_returnsStringMessage() {
        String body = """
                {"detail": "some plain error string"}
                """;
        var ex = makeException(422, body);

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNotNull();
        assertThat(info.userMessage()).contains("some plain error string");
    }

    @Test
    void parseFastApiError_emptyBody_returnsNull() {
        var ex = makeException(422, "");

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNull();
    }

    @Test
    void parseFastApiError_422InvalidJson_returnsNull() {
        var ex = makeException(422, "not json at all");

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNull();
    }

    @Test
    void parseFastApiError_soteriaDetails_includeMissingArtifactsList() {
        String body = """
                {
                  "detail": {
                    "error": "soteria_preprocessing_unavailable",
                    "missing_artifacts": ["file1.npy","file2.csv"]
                  }
                }
                """;
        var ex = makeException(422, body);

        FlightAnalysisService.FastApiErrorInfo info = service.parseFastApiError(ex);

        assertThat(info).isNotNull();
        assertThat(info.details().get("missing_artifacts")).isInstanceOf(List.class);
    }
}
