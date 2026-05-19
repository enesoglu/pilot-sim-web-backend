package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.FlightAnalysisCreateRequest;
import com.pilot.sim.dto.response.FlightAnalysisResponse;
import com.pilot.sim.entity.FlightAnalysis;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface FlightAnalysisMapper {

    @Mapping(target = "flight.id", source = "flightId")
    FlightAnalysis toEntity(FlightAnalysisCreateRequest request);

    @Mapping(target = "flightId",          source = "flight.id")
    @Mapping(target = "hasVideo",          expression = "java(entity.getFlight().getVideoPath() != null)")
    @Mapping(target = "inputMode",         source = "inputMode")
    @Mapping(target = "actualCrewIdUsed",  source = "actualCrewIdUsed")
    @Mapping(target = "crewIdFallback",    source = "crewIdFallback")
    @Mapping(target = "knownReplay",       source = "knownReplay")
    // JSON-parsed fields set by FlightService.getAnalysis() after mapping
    @Mapping(target = "modelVersions",     ignore = true)
    @Mapping(target = "dataQuality",       ignore = true)
    @Mapping(target = "processingWarnings",ignore = true)
    @Mapping(target = "score",             ignore = true)
    @Mapping(target = "profile",           ignore = true)
    @Mapping(target = "performanceLevel",  ignore = true)
    FlightAnalysisResponse toResponse(FlightAnalysis entity);
}
