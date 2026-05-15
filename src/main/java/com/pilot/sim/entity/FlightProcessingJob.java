package com.pilot.sim.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "flight_processing_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlightProcessingJob {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flight_id", nullable = false)
    private Flight flight;

    @Column(name = "model_version")
    private String modelVersion;

    private String status;

    // ── V2 progress fields ─────────────────────────────────────────────────────
    // Populated by FastAPI progress callbacks (Session 3) or by FlightAnalysisService.

    /** Current processing stage, e.g. VALIDATING_INPUT, RUNNING_STRESS_MODEL. */
    @Column(name = "stage")
    private String stage;

    /** Overall progress percentage [0.0 – 100.0]. */
    @Column(name = "progress_pct")
    private Double progressPct;

    /** Human-readable message describing the current step. */
    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    /** Index of the current step (1-based). */
    @Column(name = "current_step")
    private Integer currentStep;

    /** Total number of steps expected for this job. */
    @Column(name = "total_steps")
    private Integer totalSteps;

    /** JSON array of accumulated warning strings from all stages. */
    @Column(name = "warnings_json", columnDefinition = "TEXT")
    private String warningsJson;

    /** Timestamp of the last progress update. Set by @PreUpdate and manual saves. */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ── Original fields ────────────────────────────────────────────────────────

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "processing_log", columnDefinition = "TEXT")
    private String processingLog;

    @PreUpdate
    @PrePersist
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
