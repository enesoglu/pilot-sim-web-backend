package com.pilot.sim.repository;

import com.pilot.sim.entity.FlightFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FlightFileRepository extends JpaRepository<FlightFile, Long> {
    List<FlightFile> findByFlightId(Long flightId);
}
