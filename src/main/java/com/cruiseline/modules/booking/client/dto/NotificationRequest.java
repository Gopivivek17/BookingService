package com.cruiseline.modules.booking.client.dto;

/**
 * Body sent to notification-service. category is a plain String (e.g.
 * "BOOKING") to keep this decoupled from the enum type.
 */
public class NotificationRequest {
    private Long userId;
    private String message;
    private String category;

    public NotificationRequest() {
    }

    public NotificationRequest(Long userId, String message, String category) {
        this.userId = userId;
        this.message = message;
        this.category = category;
    }

    public Long getUserId() {
        return userId;
    }

    public String getMessage() {
        return message;
    }

    public String getCategory() {
        return category;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public void setCategory(String category) {
        this.category = category;
    }
}
