package com.pilot.sim.dto.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructorNoteCreateDto {
    private Long pilotId;
    private String text;
}
