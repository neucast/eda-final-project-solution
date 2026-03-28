package com.delivereats.rider.infrastructure.adapter.out.event;

import com.delivereats.rider.application.dto.NotificationRequest;
import com.delivereats.rider.application.dto.NotificationResponse;
import com.delivereats.rider.domain.event.RiderAssignedEvent;
import com.delivereats.rider.domain.port.out.NotificationPort;
import com.delivereats.shared.infrastructure.messaging.EventBus;

import java.util.UUID;

public class EventBusNotificationAdapter implements NotificationPort {

    private static final String TOPIC = "rider.assigned";

    private final EventBus eventBus;

    public EventBusNotificationAdapter(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public NotificationResponse sendNotification(NotificationRequest request) {
        RiderAssignedEvent event = new RiderAssignedEvent(
                request.orderId(),
                UUID.randomUUID().toString(),
                request.customerName(),
                30
        );
        eventBus.publish(TOPIC, event);
        System.out.println("[RiderService] Published RiderAssignedEvent to " + TOPIC + " for order: " + request.orderId());
        return new NotificationResponse(null, true);
    }
}
