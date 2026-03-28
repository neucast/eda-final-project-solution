package com.delivereats.order.infrastructure.adapter.out.event;

import com.delivereats.order.application.dto.KitchenConfirmationRequest;
import com.delivereats.order.application.dto.KitchenConfirmationResponse;
import com.delivereats.order.domain.event.OrderCreatedEvent;
import com.delivereats.order.domain.port.out.KitchenPort;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class EventBusKitchenAdapter implements KitchenPort {

    private static final String TOPIC = "orders.created";

    private final EventBus eventBus;

    public EventBusKitchenAdapter(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public KitchenConfirmationResponse requestConfirmation(KitchenConfirmationRequest request) {
        OrderCreatedEvent event = new OrderCreatedEvent(
                request.orderId(),
                "customer-1",
                request.customerName(),
                request.restaurantName(),
                request.items(),
                request.totalAmount()
        );
        eventBus.publish(TOPIC, event);
        System.out.println("[OrderService] Published OrderCreatedEvent to " + TOPIC + " for order: " + request.orderId());
        return new KitchenConfirmationResponse(true, 0);
    }
}
