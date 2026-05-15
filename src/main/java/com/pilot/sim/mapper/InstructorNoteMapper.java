package com.pilot.sim.mapper;

import com.pilot.sim.dto.response.InstructorNoteDto;
import com.pilot.sim.entity.InstructorNote;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface InstructorNoteMapper {

    @Mapping(source = "pilot.id", target = "pilotId")
    @Mapping(source = "author.id", target = "authorId")
    @Mapping(source = "author.fullName", target = "authorName")
    @Mapping(source = "author.role", target = "authorRole")
    @Mapping(source = "createdAt", target = "timestamp")
    InstructorNoteDto toDto(InstructorNote instructorNote);
}
