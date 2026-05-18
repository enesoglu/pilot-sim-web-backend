package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.FlightEpochCreateRequest;
import com.pilot.sim.dto.response.FlightEpochResponse;
import com.pilot.sim.entity.FlightEpoch;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface FlightEpochMapper {

    @Mapping(target = "flight.id", source = "flightId")
    FlightEpoch toEntity(FlightEpochCreateRequest request);

    @Mapping(target = "flightId", source = "flight.id")
    @Mapping(target = "cognitiveExplanation", ignore = true)
    @Mapping(target = "stressExplanation", ignore = true)
    FlightEpochResponse toResponse(FlightEpoch entity);
}
