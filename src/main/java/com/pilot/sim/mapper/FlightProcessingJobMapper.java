package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.FlightProcessingJobCreateRequest;
import com.pilot.sim.dto.response.FlightProcessingJobResponse;
import com.pilot.sim.entity.FlightProcessingJob;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface FlightProcessingJobMapper {

    @Mapping(target = "flight.id", source = "flightId")
    FlightProcessingJob toEntity(FlightProcessingJobCreateRequest request);

    @Mapping(target = "flightId", source = "flight.id")
    FlightProcessingJobResponse toResponse(FlightProcessingJob entity);
}
