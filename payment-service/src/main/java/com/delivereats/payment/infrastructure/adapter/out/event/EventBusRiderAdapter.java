package com.delivereats.payment.infrastructure.adapter.out.event;

import com.delivereats.payment.application.dto.AssignRiderRequest;
import com.delivereats.payment.application.dto.AssignRiderResponse;
import com.delivereats.payment.domain.event.PaymentCompletedEvent;
import com.delivereats.payment.domain.port.out.RiderPort;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class EventBusRiderAdapter implements RiderPort {

    private static final String TOPIC = "payment.completed";

    private final EventBus eventBus;

    public EventBusRiderAdapter(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public AssignRiderResponse requestRider(AssignRiderRequest request) {
        PaymentCompletedEvent event = new PaymentCompletedEvent(
                request.orderId(),
                request.paymentId(),
                request.amount(),
                request.transactionId()
        );
        eventBus.publish(TOPIC, event);
        System.out.println("[PaymentService] Published PaymentCompletedEvent to " + TOPIC + " for order: " + request.orderId());
        return new AssignRiderResponse(null, "pending", 0);
    }
}
