package com.pilot.sim.repository;

import com.pilot.sim.entity.FlightEpoch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FlightEpochRepository extends JpaRepository<FlightEpoch, Long> {
    List<FlightEpoch> findByFlightId(Long flightId);
    List<FlightEpoch> findByFlightIdOrderByEpochIndexAsc(Long flightId);
}
