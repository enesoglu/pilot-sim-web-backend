package com.pilot.sim.controller;

import com.pilot.sim.dto.request.InstructorNoteCreateDto;
import com.pilot.sim.dto.response.InstructorNoteDto;
import com.pilot.sim.security.CustomUserDetails;
import com.pilot.sim.service.InstructorNoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/instructor-notes")
@RequiredArgsConstructor
public class InstructorNoteController {

    private final InstructorNoteService instructorNoteService;

    @GetMapping
    public ResponseEntity<List<InstructorNoteDto>> getNotes(@RequestParam Long pilotId) {
        return ResponseEntity.ok(instructorNoteService.getNotesForPilot(pilotId));
    }

    @PostMapping
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public ResponseEntity<InstructorNoteDto> createNote(
            @RequestBody InstructorNoteCreateDto dto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        InstructorNoteDto createdNote = instructorNoteService.createNote(dto, currentUser.user());
        return ResponseEntity.status(HttpStatus.CREATED).body(createdNote);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public ResponseEntity<Void> deleteNote(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        instructorNoteService.deleteNote(id, currentUser.user());
        return ResponseEntity.noContent().build();
    }
}
