package com.pilot.sim.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pilot.sim.dto.fastapi.v2.V2FeedbackResultDto;
import com.pilot.sim.dto.fastapi.v2.V2PerformanceResultDto;
import com.pilot.sim.dto.response.FlightAnalysisResponse;
import com.pilot.sim.dto.response.FlightEpochResponse;
import com.pilot.sim.dto.response.FlightFeedbackResponse;
import com.pilot.sim.dto.response.FlightResponse;
import com.pilot.sim.entity.*;
import com.pilot.sim.mapper.FlightAnalysisMapper;
import com.pilot.sim.mapper.FlightEpochMapper;
import com.pilot.sim.mapper.FlightMapper;
import com.pilot.sim.repository.*;
import com.pilot.sim.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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
    private final ObjectMapper                  objectMapper;

    @Value("${video.max-size-bytes:4294967296}")
    private long videoMaxSizeBytes;

    // Cache: flightId → absolute videoPath (empty string = confirmed no video).
    // Eliminates one DB query per range request — critical when rapid seeking fires
    // 30+ concurrent requests and exhausts the Hikari pool.
    private final ConcurrentHashMap<Long, String> videoPathCache = new ConcurrentHashMap<>();

    private static final Set<String> ALLOWED_VIDEO_TYPES = Set.of(
            "video/mp4", "video/webm", "video/quicktime", "video/x-matroska"
    );
    private static final Set<String> ALLOWED_VIDEO_EXTENSIONS = Set.of(
            ".mp4", ".webm", ".mov", ".mkv"
    );
    private static final Set<String> ALLOWED_CREW_IDS = Set.of(
            "c1", "c2", "c3", "c4", "c5", "c6", "c7", "c8", "c9", "c10", "c11", "c13"
    );

    /**
     * Upload a flight CSV, create DB records, then kick off async analysis.
     */
    public FlightResponse uploadFlight(Long userId, Long scenarioId, String crewId, MultipartFile file, CustomUserDetails currentUserDetails) {
        User     user     = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        Scenario scenario = scenarioRepository.findById(scenarioId)
                .orElseThrow(() -> new IllegalArgumentException("Scenario not found: " + scenarioId));
        if (Boolean.FALSE.equals(scenario.getActive())) {
            throw new IllegalArgumentException("Scenario is inactive and cannot accept uploads: " + scenarioId);
        }
        String normalizedCrewId = normalizeCrewId(crewId);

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
                .crewId(normalizedCrewId)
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

        String originalFilename = file.getOriginalFilename() != null
                ? file.getOriginalFilename() : "flight.csv";

        final Long   flightId   = flight.getId();
        final Long   jobId      = job.getId();
        final String fname      = originalFilename;
        final String savedPath  = storagePath;  // file already saved to disk — pass path, not bytes

        // Register async call to run AFTER this transaction commits —
        // so the FlightProcessingJob row is visible to the async thread.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                flightAnalysisService.analyzeAsync(flightId, savedPath, fname, normalizedCrewId, jobId);
            }
        });

        return flightMapper.toResponse(flight);
    }

    @Transactional(readOnly = true)
    public List<com.pilot.sim.dto.response.FlightListItemResponse> getFlightsByUser(Long userId) {
        return flightRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toListItem).toList();
    }

    @Transactional(readOnly = true)
    public List<com.pilot.sim.dto.response.FlightListItemResponse> getAllFlights() {
        return flightRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toListItem).toList();
    }

    private com.pilot.sim.dto.response.FlightListItemResponse toListItem(Flight f) {
        var a = f.getAnalysis();
        // Extract canonical score from performance_json and PAAS profile from feedback_json.
        // Falls back to null if JSON is absent or unparseable.
        Float  score            = null;
        String performanceLevel = null;
        String profile          = null;
        if (a != null) {
            score            = extractPerformanceScore(a.getPerformanceJson());
            performanceLevel = extractPerformanceLevel(a.getPerformanceJson());
            profile          = extractPaasProfile(a.getFeedbackJson());
        }
        return com.pilot.sim.dto.response.FlightListItemResponse.builder()
                .id(f.getId())
                .userId(f.getUser().getId())
                .pilotName(f.getUser().getFullName())
                .scenarioId(f.getScenario().getId())
                .status(f.getStatus())
                .createdAt(f.getCreatedAt())
                .durationSeconds(f.getDurationSeconds())
                .score(score)
                .profile(profile)
                .performanceLevel(performanceLevel)
                .peakStressPct(a != null ? a.getPeakStressPct() : null)
                .highStressDurationPct(a != null ? a.getHighStressDurationPct() : null)
                .avgCognitiveLoadPct(a != null ? a.getAvgCognitiveLoadPct() : null)
                .totalEpochs(a != null ? a.getTotalEpochs() : null)
                .stressModelOk(a != null ? a.getStressModelOk() : null)
                .loadModelOk(a != null ? a.getLoadModelOk() : null)
                .knownReplay(a != null ? a.getKnownReplay() : null)
                .build();
    }

    /** Cheap extractor: parses just the `.score` field out of performance_json. */
    private Float extractPerformanceScore(String performanceJson) {
        if (performanceJson == null || performanceJson.isBlank()) return null;
        try {
            var node = objectMapper.readTree(performanceJson);
            var sc = node.get("score");
            if (sc == null || sc.isNull()) return null;
            return (float) sc.asDouble();
        } catch (Exception e) {
            return null;
        }
    }

    /** Cheap extractor: parses just the `.profile` field out of performance_json (5-level performance level). */
    private String extractPerformanceLevel(String performanceJson) {
        if (performanceJson == null || performanceJson.isBlank()) return null;
        try {
            var node = objectMapper.readTree(performanceJson);
            var p = node.get("profile");
            return (p == null || p.isNull()) ? null : p.asText();
        } catch (Exception e) {
            return null;
        }
    }

    /** Cheap extractor: parses just `.data.profil` (the PAAS 4-quadrant pilot profile) out of feedback_json. */
    private String extractPaasProfile(String feedbackJson) {
        if (feedbackJson == null || feedbackJson.isBlank()) return null;
        try {
            var node = objectMapper.readTree(feedbackJson);
            var data = node.get("data");
            if (data == null || data.isNull()) return null;
            var profil = data.get("profil");
            return (profil == null || profil.isNull()) ? null : profil.asText();
        } catch (Exception e) {
            return null;
        }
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
        FlightAnalysisResponse response = analysisMapper.toResponse(analysis);
        // Populate JSON-parsed v2 extended fields that MapStruct cannot handle directly
        response.setModelVersions(parseJson(analysis.getModelVersionsJson(),
                new TypeReference<java.util.Map<String, String>>() {}));
        response.setDataQuality(parseJson(analysis.getDataQualityJson(),
                new TypeReference<java.util.Map<String, Object>>() {}));
        response.setProcessingWarnings(parseJson(analysis.getProcessingWarningsJson(),
                new TypeReference<java.util.List<String>>() {}));
        // Canonical score + profile — extracted from the same JSON columns used
        // by FlightListItem so the analysis endpoint and list endpoint agree.
        response.setScore(extractPerformanceScore(analysis.getPerformanceJson()));
        response.setPerformanceLevel(extractPerformanceLevel(analysis.getPerformanceJson()));
        response.setProfile(extractPaasProfile(analysis.getFeedbackJson()));
        return response;
    }

    private <T> T parseJson(String json, TypeReference<T> type) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("Failed to parse JSON field: {}", e.getMessage());
            return null;
        }
    }

    @Transactional(readOnly = true)
    public List<FlightEpochResponse> getEpochs(Long flightId) {
        return flightEpochRepository.findByFlightIdOrderByEpochIndexAsc(flightId)
                .stream()
                .map(epoch -> {
                    FlightEpochResponse r = epochMapper.toResponse(epoch);
                    if (epoch.getCognitiveExplanationJson() != null) {
                        try {
                            r.setCognitiveExplanation(objectMapper.readValue(
                                    epoch.getCognitiveExplanationJson(),
                                    new TypeReference<List<java.util.Map<String, Object>>>() {}));
                        } catch (Exception ex) {
                            log.warn("Failed to deserialize cognitiveExplanationJson for epoch {}: {}",
                                    epoch.getEpochIndex(), ex.getMessage());
                        }
                    }
                    if (epoch.getStressExplanationJson() != null) {
                        try {
                            r.setStressExplanation(objectMapper.readValue(
                                    epoch.getStressExplanationJson(),
                                    new TypeReference<List<java.util.Map<String, Object>>>() {}));
                        } catch (Exception ex) {
                            log.warn("Failed to deserialize stressExplanationJson for epoch {}: {}",
                                    epoch.getEpochIndex(), ex.getMessage());
                        }
                    }
                    return r;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public String getFlightStatus(Long flightId) {
        return flightRepository.findById(flightId)
                .map(Flight::getStatus)
                .orElse("NOT_FOUND");
    }

    /**
     * GET /api/flights/{id}/feedback
     *
     * Reads persisted feedback_json and performance_json from FlightAnalysis.
     * Returns an available=false response with a precise reason if feedback was
     * not generated (missing IFD features, no baselines, etc.) rather than 404,
     * so the frontend FeedbackTab handles both states without special-casing.
     *
     * Throws IllegalArgumentException (→ 404) if no analysis exists yet.
     */
    @Transactional(readOnly = true)
    public FlightFeedbackResponse getFeedback(Long flightId) {
        FlightAnalysis analysis = flightAnalysisRepository.findByFlightId(flightId)
                .orElseThrow(() -> new IllegalArgumentException("Analysis not ready for flight " + flightId));

        V2FeedbackResultDto feedback = parseJson(analysis.getFeedbackJson(), V2FeedbackResultDto.class);
        V2PerformanceResultDto perf  = parseJson(analysis.getPerformanceJson(), V2PerformanceResultDto.class);

        FlightFeedbackResponse.PerformanceDto perfDto = null;
        if (perf != null) {
            perfDto = FlightFeedbackResponse.PerformanceDto.builder()
                    .available(Boolean.TRUE.equals(perf.getAvailable()))
                    .unavailableReason(perf.getUnavailableReason())
                    .score(perf.getScore())
                    .profile(perf.getProfile())
                    .features(perf.getFeatures())
                    .build();
        }

        if (feedback == null || !Boolean.TRUE.equals(feedback.getAvailable())) {
            String reason = feedback != null ? feedback.getUnavailableReason()
                    : "Feedback not generated for this flight (pre-v2 or processing failed)";
            return FlightFeedbackResponse.builder()
                    .available(false)
                    .unavailableReason(reason)
                    .performance(perfDto)
                    .build();
        }

        return FlightFeedbackResponse.builder()
                .available(true)
                .data(feedback.getData())
                .performance(perfDto)
                .build();
    }

    @SuppressWarnings("unchecked")
    private <T> T parseJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("Failed to parse JSON field as {}: {}", type.getSimpleName(), e.getMessage());
            return null;
        }
    }

    // ── Video upload ─────────────────────────────────────────────────────────

    public void uploadVideo(Long flightId, MultipartFile video) {
        validateVideo(video);

        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found: " + flightId));

        try {
            // Co-locate with the flight's CSV files — absolute path avoids Part.write() quirks
            Path flightDir = flightDir(flightId);
            Files.createDirectories(flightDir);

            // Remove previous video if one exists
            if (flight.getVideoPath() != null) {
                Files.deleteIfExists(Paths.get(flight.getVideoPath()));
            }

            String ext = resolveExtension(video.getOriginalFilename(), video.getContentType());
            Path target = flightDir.resolve("flight_video" + ext);

            // Copy via InputStream — bypasses Part.write() temp-dir resolution
            try (var in = video.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }

            flight.setVideoPath(target.toString());
            flightRepository.save(flight);
            videoPathCache.put(flightId, target.toString()); // keep cache warm
        } catch (IOException e) {
            throw new RuntimeException("Video storage failed", e);
        }
    }

    // ── Video streaming (range-request support) ───────────────────────────────
    // Uses StreamingResponseBody — no special message converter needed.
    // NOT_SUPPORTED: no transaction opened here. The cache avoids any DB call on
    // repeat range requests; only a cache-miss (first request per flight) hits the DB
    // via the repository's own micro-transaction.

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ResponseEntity<StreamingResponseBody> streamVideo(Long flightId, HttpHeaders headers) {
        String cachedPath = videoPathCache.computeIfAbsent(flightId, id ->
                flightRepository.findById(id)
                        .map(f -> f.getVideoPath() != null ? f.getVideoPath() : "")
                        .orElse(""));

        if (cachedPath.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Path videoPath = Paths.get(cachedPath);
        if (!Files.exists(videoPath)) {
            return ResponseEntity.notFound().build();
        }

        MediaType mediaType = MediaTypeFactory
                .getMediaType(videoPath.getFileName().toString())
                .orElse(MediaType.parseMediaType("video/mp4"));

        try {
            long contentLength = Files.size(videoPath);
            List<HttpRange> ranges = headers.getRange();

            if (ranges.isEmpty()) {
                // No Range header — serve the first 512 KB so the browser gets the
                // metadata it needs, then switches to proper range requests for playback.
                // Streaming the whole file here would hold an async thread for minutes.
                long initialEnd    = Math.min(512 * 1024L - 1, contentLength - 1);
                long initialLength = initialEnd + 1;
                StreamingResponseBody body = out -> {
                    try (var in = Files.newInputStream(videoPath)) {
                        byte[] buf = new byte[65_536];
                        long remaining = initialLength;
                        int read;
                        while (remaining > 0 &&
                               (read = in.read(buf, 0, (int) Math.min(buf.length, remaining))) != -1) {
                            out.write(buf, 0, read);
                            remaining -= read;
                        }
                    } catch (IOException e) {
                        log.debug("Video stream interrupted (initial segment, flight {}): {}", flightId, e.getMessage());
                    }
                };
                return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                        .contentType(mediaType)
                        .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                        .header(HttpHeaders.CONTENT_RANGE, "bytes 0-" + initialEnd + "/" + contentLength)
                        .contentLength(initialLength)
                        .body(body);
            }

            HttpRange range    = ranges.get(0);
            long start         = range.getRangeStart(contentLength);
            long end           = range.getRangeEnd(contentLength);
            long length        = end - start + 1;

            StreamingResponseBody body = out -> {
                try (var in = Files.newInputStream(videoPath)) {
                    in.skipNBytes(start);
                    byte[] buf = new byte[65_536];
                    long remaining = length;
                    int read;
                    while (remaining > 0 &&
                           (read = in.read(buf, 0, (int) Math.min(buf.length, remaining))) != -1) {
                        out.write(buf, 0, read);
                        remaining -= read;
                    }
                } catch (IOException e) {
                    // Normal when the browser seeks: it aborts the current range request
                    // and fires a new one. Log at DEBUG only — not an application error.
                    log.debug("Video stream interrupted (range {}-{}, flight {}): {}", start, end, flightId, e.getMessage());
                }
            };

            return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                    .contentType(mediaType)
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + contentLength)
                    .contentLength(length)
                    .body(body);
        } catch (IOException e) {
            log.error("Failed to stream video for flight {}", flightId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // ── Flight deletion (cleans up all files on disk) ─────────────────────────

    public void deleteFlight(Long flightId) {
        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found: " + flightId));

        // Delete the entire flight directory (CSV files + video) before removing DB rows
        Path dir = flightDir(flightId);
        if (Files.exists(dir)) {
            try (var walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); }
                    catch (IOException ex) { log.warn("Could not delete {}", p, ex); }
                });
            } catch (IOException e) {
                log.warn("Could not clean up directory for flight {}", flightId, e);
            }
        }

        flightRepository.delete(flight);
        videoPathCache.remove(flightId);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Returns the absolute path to the per-flight upload directory. */
    private Path flightDir(Long flightId) {
        return Paths.get("uploads", "flights", flightId.toString()).toAbsolutePath();
    }

    private void validateVideo(MultipartFile video) {
        if (video == null || video.isEmpty()) {
            throw new IllegalArgumentException("Video file is empty");
        }
        String contentType = video.getContentType();
        String filename    = video.getOriginalFilename() != null ? video.getOriginalFilename().toLowerCase() : "";
        String ext         = filename.contains(".") ? filename.substring(filename.lastIndexOf('.')) : "";

        boolean validType = contentType != null && ALLOWED_VIDEO_TYPES.contains(contentType);
        boolean validExt  = ALLOWED_VIDEO_EXTENSIONS.contains(ext);
        if (!validType && !validExt) {
            throw new IllegalArgumentException("Unsupported video format. Allowed: mp4, webm, mov");
        }
        if (video.getSize() > videoMaxSizeBytes) {
            throw new IllegalArgumentException(
                    "Video exceeds maximum allowed size of " + (videoMaxSizeBytes / 1024 / 1024 / 1024) + " GB");
        }
    }

    private String resolveExtension(String filename, String contentType) {
        if (filename != null && filename.contains(".")) {
            return filename.substring(filename.lastIndexOf('.')).toLowerCase();
        }
        if (contentType == null) return ".mp4";
        return switch (contentType) {
            case "video/webm"     -> ".webm";
            case "video/quicktime"-> ".mov";
            default               -> ".mp4";
        };
    }

    private String saveFileToDisk(MultipartFile file, Long flightId) {
        try {
            Path uploadDir = Paths.get("uploads", "flights", flightId.toString());
            Files.createDirectories(uploadDir);
            String filename = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path target = uploadDir.resolve(filename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return target.toString();
        } catch (IOException e) {
            throw new RuntimeException("File storage failed", e);
        }
    }

    private String normalizeCrewId(String crewId) {
        if (crewId == null) {
            throw new IllegalArgumentException("Crew ID is required");
        }
        String normalized = crewId.trim().toLowerCase();
        if (!ALLOWED_CREW_IDS.contains(normalized)) {
            throw new IllegalArgumentException("Invalid crew ID. Allowed values: " + String.join(", ", ALLOWED_CREW_IDS));
        }
        return normalized;
    }

}
