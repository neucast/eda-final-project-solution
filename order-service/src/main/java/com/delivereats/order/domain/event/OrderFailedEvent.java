package com.delivereats.order.domain.event;

import com.delivereats.shared.domain.event.DomainEvent;

/**
 * Published to the {@code orders.failed} topic when an order cannot be processed
 * after exhausting all retries (i.e., a message was sent to a DLQ).
 * The Notification Service subscribes to this topic to inform the customer.
 */
public record OrderFailedEvent(
        String orderId,
        String failedTopic,
        String reason
) implements DomainEvent {
}
