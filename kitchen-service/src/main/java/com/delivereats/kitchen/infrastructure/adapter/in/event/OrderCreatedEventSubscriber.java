package com.delivereats.kitchen.infrastructure.adapter.in.event;

import com.delivereats.kitchen.application.dto.KitchenConfirmationRequest;
import com.delivereats.kitchen.domain.event.OrderCreatedEvent;
import com.delivereats.kitchen.domain.port.in.ConfirmOrderUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class OrderCreatedEventSubscriber {

    private static final String TOPIC = "orders.created";
    private static final String CONSUMER_GROUP = "kitchen-service-group";

    private final EventBus eventBus;
    private final ConfirmOrderUseCase confirmOrderUseCase;

    /** In-process idempotency guard — prevents duplicate kitchen confirmations. */
    private final Set<String> processedOrderIds = ConcurrentHashMap.newKeySet();

    public OrderCreatedEventSubscriber(EventBus eventBus, ConfirmOrderUseCase confirmOrderUseCase) {
        this.eventBus = eventBus;
        this.confirmOrderUseCase = confirmOrderUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, OrderCreatedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[KitchenService] Subscribed to topic: " + TOPIC);
    }

    private void handle(OrderCreatedEvent event) {
        if (processedOrderIds.contains(event.orderId())) {
            System.out.println("[KitchenService][Idempotency] Order " + event.orderId() + " already processed — skipping duplicate.");
            return;
        }
        System.out.println("[KitchenService] Received OrderCreatedEvent for order: " + event.orderId());
        KitchenConfirmationRequest request = new KitchenConfirmationRequest(
                event.orderId(),
                event.items(),
                event.restaurantName()
        );
        confirmOrderUseCase.confirmOrder(request);
        processedOrderIds.add(event.orderId());
    }
}
