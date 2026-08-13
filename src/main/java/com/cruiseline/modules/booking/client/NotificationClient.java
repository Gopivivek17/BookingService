package com.cruiseline.modules.booking.client;

import com.cruiseline.modules.booking.client.dto.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Client to notification-service. That service doesn't exist yet — the
 * NotificationService gateway wraps calls to this in a try/catch so a failure
 * is harmless until it's built.
 */
@FeignClient(name = "NOTIFICATION-SERVICE")
public interface NotificationClient {

    @PostMapping("/api/notifications/internal/send")
    void send(@RequestBody NotificationRequest request);
}
