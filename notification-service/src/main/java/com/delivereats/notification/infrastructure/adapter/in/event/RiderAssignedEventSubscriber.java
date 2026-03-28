package com.delivereats.notification.infrastructure.adapter.in.event;

import com.delivereats.notification.application.dto.NotificationRequest;
import com.delivereats.notification.domain.event.RiderAssignedEvent;
import com.delivereats.notification.domain.port.in.SendNotificationUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class RiderAssignedEventSubscriber {

    private static final String TOPIC = "rider.assigned";
    private static final String CONSUMER_GROUP = "notification-service-group";

    private final EventBus eventBus;
    private final SendNotificationUseCase sendNotificationUseCase;

    public RiderAssignedEventSubscriber(EventBus eventBus, SendNotificationUseCase sendNotificationUseCase) {
        this.eventBus = eventBus;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, RiderAssignedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[NotificationService] Subscribed to topic: " + TOPIC);
    }

    private void handle(RiderAssignedEvent event) {
        System.out.println("[NotificationService] Received RiderAssignedEvent for order: " + event.orderId());
        NotificationRequest request = new NotificationRequest(
                event.orderId(),
                "RIDER_ASSIGNED",
                event.riderName(),
                "Rider " + event.riderName() + " asignado a tu pedido. ETA: " + event.estimatedMinutes() + " min"
        );
        sendNotificationUseCase.sendNotification(request);
    }
}
