package com.delivereats.payment.infrastructure.adapter.in.event;

import com.delivereats.payment.application.dto.PaymentRequest;
import com.delivereats.payment.domain.event.KitchenConfirmedEvent;
import com.delivereats.payment.domain.port.in.ProcessPaymentUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class KitchenConfirmedEventSubscriber {

    private static final String TOPIC = "kitchen.confirmed";
    private static final String CONSUMER_GROUP = "payment-service-group";

    private final EventBus eventBus;
    private final ProcessPaymentUseCase processPaymentUseCase;

    /** In-process idempotency guard — prevents duplicate payment processing. */
    private final Set<String> processedOrderIds = ConcurrentHashMap.newKeySet();

    public KitchenConfirmedEventSubscriber(EventBus eventBus, ProcessPaymentUseCase processPaymentUseCase) {
        this.eventBus = eventBus;
        this.processPaymentUseCase = processPaymentUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, KitchenConfirmedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[PaymentService] Subscribed to topic: " + TOPIC);
    }

    private void handle(KitchenConfirmedEvent event) {
        if (processedOrderIds.contains(event.orderId())) {
            System.out.println("[PaymentService][Idempotency] Order " + event.orderId() + " already processed — skipping duplicate.");
            return;
        }
        System.out.println("[PaymentService] Received KitchenConfirmedEvent for order: " + event.orderId());
        PaymentRequest request = new PaymentRequest(
                event.orderId(),
                event.totalAmount(),
                event.customerName() != null ? event.customerName() : "customer"
        );
        processPaymentUseCase.processPayment(request);
        processedOrderIds.add(event.orderId());
    }
}
