package com.delivereats.notification.infrastructure.adapter.out.event;

import com.delivereats.notification.application.dto.CreateTrackingRequest;
import com.delivereats.notification.application.dto.TrackingResponse;
import com.delivereats.notification.domain.event.NotificationSentEvent;
import com.delivereats.notification.domain.port.out.TrackingPort;
import com.delivereats.shared.infrastructure.messaging.EventBus;

public class EventBusTrackingAdapter implements TrackingPort {

    private static final String TOPIC = "notification.sent";

    private final EventBus eventBus;

    public EventBusTrackingAdapter(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public TrackingResponse createTracking(CreateTrackingRequest request) {
        NotificationSentEvent event = new NotificationSentEvent(
                request.orderId(),
                "RIDER_ASSIGNED",
                "customer",
                request.riderName(),
                request.estimatedArrival()
        );
        eventBus.publish(TOPIC, event);
        System.out.println("[NotificationService] Published NotificationSentEvent to " + TOPIC + " for order: " + request.orderId());
        return new TrackingResponse(null, "PENDING", request.riderName(), request.estimatedArrival());
    }
}
