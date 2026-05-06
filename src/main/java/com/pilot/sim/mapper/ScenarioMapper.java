package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.ScenarioCreateRequest;
import com.pilot.sim.dto.response.ScenarioResponse;
import com.pilot.sim.entity.Scenario;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ScenarioMapper {
    Scenario toEntity(ScenarioCreateRequest request);
    ScenarioResponse toResponse(Scenario entity);
}
