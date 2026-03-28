package com.delivereats.notification.domain.event;

/**
 * Local representation of the upstream {@code OrderFailedEvent} consumed from
 * the {@code orders.failed} topic. Field names match the JSON published by the
 * Order Service's DLQ failure handler.
 */
public record OrderFailedEvent(
        String orderId,
        String failedTopic,
        String reason
) {
}
