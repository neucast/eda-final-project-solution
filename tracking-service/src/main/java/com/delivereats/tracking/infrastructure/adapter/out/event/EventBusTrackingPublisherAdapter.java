package com.delivereats.tracking.infrastructure.adapter.out.event;

import com.delivereats.shared.infrastructure.messaging.EventBus;
import com.delivereats.tracking.domain.event.TrackingCreatedEvent;
import com.delivereats.tracking.domain.port.out.TrackingEventPublisherPort;

public class EventBusTrackingPublisherAdapter implements TrackingEventPublisherPort {

    private static final String TOPIC = "tracking.created";

    private final EventBus eventBus;

    public EventBusTrackingPublisherAdapter(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public void publishTrackingCreated(TrackingCreatedEvent event) {
        eventBus.publish(TOPIC, event);
        System.out.println("[TrackingService] Published TrackingCreatedEvent to " + TOPIC + " for order: " + event.orderId());
    }
}
