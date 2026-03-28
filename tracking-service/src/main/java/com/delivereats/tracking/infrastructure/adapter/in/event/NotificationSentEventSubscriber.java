package com.delivereats.tracking.infrastructure.adapter.in.event;

import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.tracking.application.dto.CreateTrackingRequest;
import com.delivereats.tracking.domain.event.NotificationSentEvent;
import com.delivereats.tracking.domain.port.in.CreateTrackingUseCase;

public class NotificationSentEventSubscriber {

    private static final String TOPIC = "notification.sent";
    private static final String CONSUMER_GROUP = "tracking-service-group";

    private final EventBus eventBus;
    private final CreateTrackingUseCase createTrackingUseCase;

    public NotificationSentEventSubscriber(EventBus eventBus, CreateTrackingUseCase createTrackingUseCase) {
        this.eventBus = eventBus;
        this.createTrackingUseCase = createTrackingUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, NotificationSentEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[TrackingService] Subscribed to topic: " + TOPIC);
    }

    private void handle(NotificationSentEvent event) {
        System.out.println("[TrackingService] Received NotificationSentEvent for order: " + event.orderId());
        String riderName = event.riderName() != null ? event.riderName() : "Rider";
        String estimatedArrival = event.estimatedArrival() != null ? event.estimatedArrival() : "30 minutes";
        CreateTrackingRequest request = new CreateTrackingRequest(event.orderId(), riderName, estimatedArrival);
        createTrackingUseCase.createTracking(request);
    }
}
