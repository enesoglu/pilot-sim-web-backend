package com.pilot.sim.repository;

import com.pilot.sim.entity.FlightProcessingJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FlightProcessingJobRepository extends JpaRepository<FlightProcessingJob, Long> {
    List<FlightProcessingJob> findByFlightId(Long flightId);
    List<FlightProcessingJob> findByStatus(String status);
}
