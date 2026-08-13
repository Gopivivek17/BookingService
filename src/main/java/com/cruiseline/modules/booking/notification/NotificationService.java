package com.cruiseline.modules.booking.notification;

import com.cruiseline.common.enums.NotificationCategory;
import com.cruiseline.modules.booking.client.NotificationClient;
import com.cruiseline.modules.booking.client.dto.NotificationRequest;
import org.springframework.stereotype.Service;

/**
 * Local façade with the SAME notify(...) signature the monolith's
 * NotificationService had, so the ported BookingService code barely changes.
 *
 * Notifications are a "nice to have", not required for a booking to be valid.
 * So this deliberately swallows failures: if notification-service isn't running
 * yet (it's built in a later step), the booking still succeeds and we just log
 * a warning. This is the standard "non-critical dependency degrades gracefully"
 * pattern.
 */
@Service
public class NotificationService {

    private final NotificationClient notificationClient;

    public void notify(Long userId, String message, NotificationCategory category) {
        try {
            notificationClient.send(new NotificationRequest(userId, message, category.name()));
        } catch (Exception e) {
            log.warn("Notification skipped (notification-service unavailable): {}", e.getMessage());
        }
    }

    public NotificationService(NotificationClient notificationClient) {
        this.notificationClient = notificationClient;
    }

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NotificationService.class);
}
