package com.pilot.sim.mapper;

import com.pilot.sim.dto.response.NotificationDto;
import com.pilot.sim.entity.Notification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface NotificationMapper {
    @Mapping(source = "isRead", target = "read")
    NotificationDto toDto(Notification notification);
}
