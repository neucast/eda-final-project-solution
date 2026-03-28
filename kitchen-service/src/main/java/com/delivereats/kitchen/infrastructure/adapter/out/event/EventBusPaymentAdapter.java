package com.delivereats.kitchen.infrastructure.adapter.out.event;

import com.delivereats.kitchen.application.dto.PaymentRequest;
import com.delivereats.kitchen.application.dto.PaymentResponse;
import com.delivereats.kitchen.domain.event.KitchenConfirmedEvent;
import com.delivereats.kitchen.domain.port.out.PaymentPort;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class EventBusPaymentAdapter implements PaymentPort {

    private static final String TOPIC = "kitchen.confirmed";

    private final EventBus eventBus;

    public EventBusPaymentAdapter(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public PaymentResponse requestPayment(PaymentRequest request) {
        KitchenConfirmedEvent event = new KitchenConfirmedEvent(
                request.orderId(),
                25,
                request.amount(),
                request.customerName()
        );
        eventBus.publish(TOPIC, event);
        System.out.println("[KitchenService] Published KitchenConfirmedEvent to " + TOPIC + " for order: " + request.orderId());
        return new PaymentResponse(null, "ACCEPTED", null);
    }
}
