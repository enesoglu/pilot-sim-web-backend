package com.pilot.sim.service;

import com.pilot.sim.dto.request.InstructorNoteCreateDto;
import com.pilot.sim.dto.response.InstructorNoteDto;
import com.pilot.sim.entity.InstructorNote;
import com.pilot.sim.entity.Role;
import com.pilot.sim.entity.User;
import com.pilot.sim.mapper.InstructorNoteMapper;
import com.pilot.sim.repository.InstructorNoteRepository;
import com.pilot.sim.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InstructorNoteService {

    private final InstructorNoteRepository instructorNoteRepository;
    private final InstructorNoteMapper instructorNoteMapper;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<InstructorNoteDto> getNotesForPilot(Long pilotId) {
        return instructorNoteRepository.findAllByPilotIdOrderByCreatedAtDesc(pilotId)
                .stream()
                .map(instructorNoteMapper::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public InstructorNoteDto createNote(InstructorNoteCreateDto dto, User author) {
        if (author.getRole() != Role.INSTRUCTOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only instructors can add notes.");
        }

        User pilot = userRepository.findById(dto.getPilotId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));

        if (pilot.getRole() != Role.PILOT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target user must be a pilot.");
        }

        InstructorNote note = InstructorNote.builder()
                .pilot(pilot)
                .author(author)
                .text(dto.getText())
                .build();

        note = instructorNoteRepository.save(note);

        // Trigger notification
        notificationService.createNotification(
                pilot,
                "feedback_received",
                "New instructor note",
                "Instructor " + author.getFullName() + " left a note on your profile.",
                "/pilots/" + pilot.getId() // Frontend route may vary, adjust if needed
        );

        return instructorNoteMapper.toDto(note);
    }

    @Transactional
    public void deleteNote(Long noteId, User currentUser) {
        InstructorNote note = instructorNoteRepository.findById(noteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found"));

        // Only the author or an admin (if any) can delete. For now, strictly the author.
        if (!note.getAuthor().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only delete your own notes.");
        }

        instructorNoteRepository.delete(note);
    }
}
