package com.pilot.sim.controller;

import com.pilot.sim.dto.response.NotificationDto;
import com.pilot.sim.dto.request.NotificationUpdateDto;
import com.pilot.sim.security.CustomUserDetails;
import com.pilot.sim.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<List<NotificationDto>> getNotifications(
            @RequestParam(required = false) Boolean unreadOnly,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        
        List<NotificationDto> notifications = notificationService.getNotificationsForUser(
                currentUser.user().getId(), unreadOnly);
        return ResponseEntity.ok(notifications);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Void> updateNotification(
            @PathVariable Long id,
            @RequestBody NotificationUpdateDto updateDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        
        notificationService.markAsRead(id, currentUser.user().getId(), updateDto);
        return ResponseEntity.noContent().build();
    }
}
