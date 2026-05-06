package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.FlightCreateRequest;
import com.pilot.sim.dto.response.FlightResponse;
import com.pilot.sim.entity.Flight;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface FlightMapper {

    @Mapping(target = "user.id", source = "userId")
    @Mapping(target = "scenario.id", source = "scenarioId")
    Flight toEntity(FlightCreateRequest request);

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "scenarioId", source = "scenario.id")
    FlightResponse toResponse(Flight entity);
}
