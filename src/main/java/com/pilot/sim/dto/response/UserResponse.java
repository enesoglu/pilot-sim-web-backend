package com.pilot.sim.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class UserResponse {
    private Long id;
    private String email;
    private String role;
    private String fullName;
    private LocalDateTime createdAt;
}
