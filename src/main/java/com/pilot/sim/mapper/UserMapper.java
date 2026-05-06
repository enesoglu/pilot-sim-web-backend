package com.pilot.sim.mapper;

import com.pilot.sim.dto.request.UserCreateRequest;
import com.pilot.sim.dto.response.UserResponse;
import com.pilot.sim.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface UserMapper {
    User toEntity(UserCreateRequest request);
    UserResponse toResponse(User entity);
}
