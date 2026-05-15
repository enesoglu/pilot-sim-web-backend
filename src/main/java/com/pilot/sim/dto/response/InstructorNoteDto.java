package com.pilot.sim.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstructorNoteDto {
    private Long id;
    private Long pilotId;
    private Long authorId;
    private String authorName;
    private String authorRole;
    private String text;
    private LocalDateTime timestamp;
}
