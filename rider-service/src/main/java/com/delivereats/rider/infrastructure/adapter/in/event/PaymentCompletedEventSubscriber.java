package com.delivereats.rider.infrastructure.adapter.in.event;

import com.delivereats.rider.application.dto.AssignRiderRequest;
import com.delivereats.rider.domain.event.PaymentCompletedEvent;
import com.delivereats.rider.domain.port.in.AssignRiderUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PaymentCompletedEventSubscriber {

    private static final String TOPIC = "payment.completed";
    private static final String CONSUMER_GROUP = "rider-service-group";

    private final EventBus eventBus;
    private final AssignRiderUseCase assignRiderUseCase;

    /** In-process idempotency guard — prevents duplicate rider assignments. */
    private final Set<String> processedOrderIds = ConcurrentHashMap.newKeySet();

    public PaymentCompletedEventSubscriber(EventBus eventBus, AssignRiderUseCase assignRiderUseCase) {
        this.eventBus = eventBus;
        this.assignRiderUseCase = assignRiderUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, PaymentCompletedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[RiderService] Subscribed to topic: " + TOPIC);
    }

    private void handle(PaymentCompletedEvent event) {
        if (processedOrderIds.contains(event.orderId())) {
            System.out.println("[RiderService][Idempotency] Order " + event.orderId() + " already processed — skipping duplicate.");
            return;
        }
        System.out.println("[RiderService] Received PaymentCompletedEvent for order: " + event.orderId());
        AssignRiderRequest request = new AssignRiderRequest(event.orderId(), "Restaurant Address");
        assignRiderUseCase.assignRider(request);
        processedOrderIds.add(event.orderId());
    }
}
