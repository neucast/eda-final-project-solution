package com.delivereats.order.infrastructure.adapter.in.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Minimal envelope used to extract the {@code orderId} from any DLQ message.
 * All domain events in this system carry an {@code orderId} field; Jackson
 * ignores the remaining fields that vary by event type.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class DlqEventPayload {

    private String orderId;

    public DlqEventPayload() {}

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }
}
