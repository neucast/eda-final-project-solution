package com.delivereats.notification.infrastructure.adapter.in.event;

import com.delivereats.notification.application.dto.NotificationRequest;
import com.delivereats.notification.domain.event.RiderAssignedEvent;
import com.delivereats.notification.domain.port.in.SendNotificationUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class RiderAssignedEventSubscriber {

    private static final String TOPIC = "rider.assigned";
    private static final String CONSUMER_GROUP = "notification-service-group";

    private final EventBus eventBus;
    private final SendNotificationUseCase sendNotificationUseCase;

    /** In-process idempotency guard — prevents duplicate rider-assigned notifications. */
    private final Set<String> processedOrderIds = ConcurrentHashMap.newKeySet();

    public RiderAssignedEventSubscriber(EventBus eventBus, SendNotificationUseCase sendNotificationUseCase) {
        this.eventBus = eventBus;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, RiderAssignedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[NotificationService] Subscribed to topic: " + TOPIC);
    }

    private void handle(RiderAssignedEvent event) {
        if (processedOrderIds.contains(event.orderId())) {
            System.out.println("[NotificationService][Idempotency] Order " + event.orderId() + " already processed — skipping duplicate.");
            return;
        }
        System.out.println("[NotificationService] Received RiderAssignedEvent for order: " + event.orderId());
        NotificationRequest request = new NotificationRequest(
                event.orderId(),
                "RIDER_ASSIGNED",
                event.riderName(),
                "Rider " + event.riderName() + " asignado a tu pedido. ETA: " + event.estimatedMinutes() + " min"
        );
        sendNotificationUseCase.sendNotification(request);
        processedOrderIds.add(event.orderId());
    }
}
