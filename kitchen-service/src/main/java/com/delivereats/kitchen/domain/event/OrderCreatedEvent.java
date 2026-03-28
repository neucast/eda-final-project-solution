package com.delivereats.kitchen.domain.event;

import com.delivereats.kitchen.application.dto.KitchenItemDto;

import java.util.List;

/**
 * Local representation of the upstream OrderCreatedEvent consumed from the 'orders.created' topic.
 * Field names match the JSON published by the Order Service for seamless deserialization.
 */
public record OrderCreatedEvent(
        String orderId,
        String customerId,
        String customerName,
        String restaurantName,
        List<KitchenItemDto> items,
        double totalAmount
) {
}
