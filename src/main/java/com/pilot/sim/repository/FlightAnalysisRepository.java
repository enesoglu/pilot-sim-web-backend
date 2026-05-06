package com.pilot.sim.repository;

import com.pilot.sim.entity.FlightAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface FlightAnalysisRepository extends JpaRepository<FlightAnalysis, Long> {
    Optional<FlightAnalysis> findByFlightId(Long flightId);
}
