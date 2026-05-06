package com.pilot.sim.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "flight_files")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlightFile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flight_id", nullable = false)
    private Flight flight;

    @Column(name = "file_kind")
    private String fileKind;

    @Column(name = "storage_path")
    private String storagePath;
}
