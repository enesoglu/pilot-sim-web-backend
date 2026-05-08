package com.pilot.sim.dto.response;

import com.pilot.sim.entity.Role;

public record AuthResponse(
        String token,
        Long id,
        String email,
        String fullName,
        Role role
) {
}
