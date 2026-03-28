package com.delivereats.rider.infrastructure.adapter.in.event;

import com.delivereats.rider.application.dto.AssignRiderRequest;
import com.delivereats.rider.domain.event.PaymentCompletedEvent;
import com.delivereats.rider.domain.port.in.AssignRiderUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class PaymentCompletedEventSubscriber {

    private static final String TOPIC = "payment.completed";
    private static final String CONSUMER_GROUP = "rider-service-group";

    private final EventBus eventBus;
    private final AssignRiderUseCase assignRiderUseCase;

    public PaymentCompletedEventSubscriber(EventBus eventBus, AssignRiderUseCase assignRiderUseCase) {
        this.eventBus = eventBus;
        this.assignRiderUseCase = assignRiderUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, PaymentCompletedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[RiderService] Subscribed to topic: " + TOPIC);
    }

    private void handle(PaymentCompletedEvent event) {
        System.out.println("[RiderService] Received PaymentCompletedEvent for order: " + event.orderId());
        AssignRiderRequest request = new AssignRiderRequest(event.orderId(), "Restaurant Address");
        assignRiderUseCase.assignRider(request);
    }
}
