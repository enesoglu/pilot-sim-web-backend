package com.pilot.sim.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "flights")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Flight {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scenario_id", nullable = false)
    private Scenario scenario;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    private String status;

    /** LOCO crew ID requested at upload time (e.g. "c1"). */
    @Column(name = "crew_id")
    private String crewId;

    /** Upload input mode determined by FastAPI (auto, legacy_model_ready_csv, etc.). */
    @Column(name = "input_mode")
    private String inputMode;

    @Column(name = "video_path")
    private String videoPath;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "flight", cascade = CascadeType.ALL)
    @Builder.Default
    private List<FlightFile> files = new ArrayList<>();

    @OneToMany(mappedBy = "flight", cascade = CascadeType.ALL)
    @Builder.Default
    private List<FlightProcessingJob> processingJobs = new ArrayList<>();

    @OneToOne(mappedBy = "flight", cascade = CascadeType.ALL)
    private FlightAnalysis analysis;

    @OneToMany(mappedBy = "flight", cascade = CascadeType.ALL)
    @Builder.Default
    private List<FlightEpoch> epochs = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}