package com.pilot.sim.service;

import com.pilot.sim.dto.response.NotificationDto;
import com.pilot.sim.dto.request.NotificationUpdateDto;
import com.pilot.sim.entity.Notification;
import com.pilot.sim.entity.User;
import com.pilot.sim.mapper.NotificationMapper;
import com.pilot.sim.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    @Transactional(readOnly = true)
    public List<NotificationDto> getNotificationsForUser(Long userId, Boolean unreadOnly) {
        List<Notification> notifications;
        if (Boolean.TRUE.equals(unreadOnly)) {
            notifications = notificationRepository.findAllByUserIdAndIsReadOrderByCreatedAtDesc(userId, false);
        } else {
            notifications = notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        }

        return notifications.stream()
                .map(notificationMapper::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public void markAsRead(Long notificationId, Long currentUserId, NotificationUpdateDto updateDto) {
        if (Boolean.TRUE.equals(updateDto.getRead())) {
            Notification notification = notificationRepository.findById(notificationId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));

            if (!notification.getUser().getId().equals(currentUserId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to update this notification");
            }

            notification.setIsRead(true);
            notificationRepository.save(notification);
        }
    }

    // Trigger methods to be called by other services
    @Transactional
    public void createNotification(User user, String kind, String title, String body, String link) {
        Notification notification = Notification.builder()
                .user(user)
                .kind(kind)
                .title(title)
                .body(body)
                .link(link)
                .isRead(false)
                .build();
        notificationRepository.save(notification);
    }
}
