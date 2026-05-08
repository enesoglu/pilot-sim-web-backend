package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;
import com.pilot.sim.entity.Role;

@Data
public class UserResponse {
    private Long id;
    private String email;
    private Role role;
    private String fullName;
    private LocalDateTime createdAt;
}
