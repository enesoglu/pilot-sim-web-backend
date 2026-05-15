package com.pilot.sim.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDto {
    private Long id;
    private String kind;
    private String title;
    private String body;
    private String link;
    private Boolean read;
    private LocalDateTime createdAt;
}
