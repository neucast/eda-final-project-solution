package com.delivereats.tracking.domain.event;

/**
 * Local representation of the upstream NotificationSentEvent consumed from the 'notification.sent' topic.
 * Field names match the JSON published by the Notification Service.
 */
public record NotificationSentEvent(
        String orderId,
        String type,
        String recipient,
        String riderName,
        String estimatedArrival
) {
}
