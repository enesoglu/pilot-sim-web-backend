package com.pilot.sim.repository;

import com.pilot.sim.entity.FlightAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

@Repository
public interface FlightAnalysisRepository extends JpaRepository<FlightAnalysis, Long> {
    Optional<FlightAnalysis> findByFlightId(Long flightId);

    @Query("SELECT AVG(fa.cpi) FROM FlightAnalysis fa")
    Double getAverageCpi();

    @Query("SELECT COUNT(u) FROM User u WHERE (SELECT AVG(fa.cpi) FROM FlightAnalysis fa JOIN fa.flight f WHERE f.user = u) < :threshold")
    Long countStudentsWithAvgCpiBelow(@Param("threshold") Double threshold);
}
