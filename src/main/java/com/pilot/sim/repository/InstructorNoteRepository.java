package com.pilot.sim.repository;

import com.pilot.sim.entity.InstructorNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InstructorNoteRepository extends JpaRepository<InstructorNote, Long> {
    List<InstructorNote> findAllByPilotIdOrderByCreatedAtDesc(Long pilotId);
}
