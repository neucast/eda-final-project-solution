package com.delivereats.payment.infrastructure.adapter.in.event;

import com.delivereats.payment.application.dto.PaymentRequest;
import com.delivereats.payment.domain.event.KitchenConfirmedEvent;
import com.delivereats.payment.domain.port.in.ProcessPaymentUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class KitchenConfirmedEventSubscriber {

    private static final String TOPIC = "kitchen.confirmed";
    private static final String CONSUMER_GROUP = "payment-service-group";

    private final EventBus eventBus;
    private final ProcessPaymentUseCase processPaymentUseCase;

    public KitchenConfirmedEventSubscriber(EventBus eventBus, ProcessPaymentUseCase processPaymentUseCase) {
        this.eventBus = eventBus;
        this.processPaymentUseCase = processPaymentUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, KitchenConfirmedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[PaymentService] Subscribed to topic: " + TOPIC);
    }

    private void handle(KitchenConfirmedEvent event) {
        System.out.println("[PaymentService] Received KitchenConfirmedEvent for order: " + event.orderId());
        PaymentRequest request = new PaymentRequest(
                event.orderId(),
                event.totalAmount(),
                event.customerName() != null ? event.customerName() : "customer"
        );
        processPaymentUseCase.processPayment(request);
    }
}
