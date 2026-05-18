package com.pilot.sim.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "scenarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Scenario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String goal;

    /** False for NASA scenarios documented but not flown in SOTERIA. */
    @Builder.Default
    private Boolean active = true;

    @OneToMany(mappedBy = "scenario", cascade = CascadeType.ALL)
    @Builder.Default
    private List<Flight> flights = new ArrayList<>();
}
