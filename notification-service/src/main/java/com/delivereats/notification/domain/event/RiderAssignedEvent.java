package com.delivereats.notification.domain.event;

/**
 * Local representation of the upstream RiderAssignedEvent consumed from the 'rider.assigned' topic.
 * Field names match the JSON published by the Rider Service.
 */
public record RiderAssignedEvent(
        String orderId,
        String riderId,
        String riderName,
        int estimatedMinutes
) {
}
