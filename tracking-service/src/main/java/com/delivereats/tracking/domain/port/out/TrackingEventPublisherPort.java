package com.delivereats.tracking.domain.port.out;

import com.delivereats.tracking.domain.event.TrackingCreatedEvent;

public interface TrackingEventPublisherPort {
    void publishTrackingCreated(TrackingCreatedEvent event);
}
