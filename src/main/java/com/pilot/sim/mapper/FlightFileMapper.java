package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.FlightFileCreateRequest;
import com.pilot.sim.dto.response.FlightFileResponse;
import com.pilot.sim.entity.FlightFile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface FlightFileMapper {

    @Mapping(target = "flight.id", source = "flightId")
    FlightFile toEntity(FlightFileCreateRequest request);

    @Mapping(target = "flightId", source = "flight.id")
    FlightFileResponse toResponse(FlightFile entity);
}
