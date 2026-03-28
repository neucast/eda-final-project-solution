package com.delivereats.payment.domain.event;

/**
 * Local representation of the upstream KitchenConfirmedEvent consumed from the 'kitchen.confirmed' topic.
 * Field names match the JSON published by the Kitchen Service.
 */
public record KitchenConfirmedEvent(
        String orderId,
        int estimatedMinutes,
        double totalAmount,
        String customerName
) {
}
