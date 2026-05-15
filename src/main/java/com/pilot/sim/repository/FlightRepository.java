package com.pilot.sim.repository;

import com.pilot.sim.entity.Flight;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FlightRepository extends JpaRepository<Flight, Long> {
    List<Flight> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Flight> findAllByOrderByCreatedAtDesc();
    List<Flight> findByUserId(Long userId);
    List<Flight> findByScenarioId(Long scenarioId);
    Optional<Flight> findByUserIdAndScenarioId(Long userId, Long scenarioId);
    Long countByStatusIn(List<String> statuses);
}
