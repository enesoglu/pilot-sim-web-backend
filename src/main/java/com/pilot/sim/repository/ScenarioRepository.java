package com.pilot.sim.repository;

import com.pilot.sim.entity.Scenario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScenarioRepository extends JpaRepository<Scenario, Long> {
    Optional<Scenario> findByCode(String code);
    List<Scenario> findAllByOrderByIdAsc();
}
