package com.delivereats.order.infrastructure.adapter.in.event;

import com.delivereats.order.domain.event.OrderFailedEvent;
import com.delivereats.order.domain.port.in.CancelOrderUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

/**
 * Listens on every DLQ topic produced by the event chain and coordinates the
 * system-level failure response:
 * <ol>
 *   <li>Cancels the order so its status reflects the permanent failure.</li>
 *   <li>Publishes an {@link OrderFailedEvent} to {@code orders.failed} so that
 *       the Notification Service can inform the customer.</li>
 * </ol>
 *
 * <p>Each DLQ topic gets its own consumer-group name so that a single handler
 * instance can subscribe to all of them without interference.
 */
public class DlqFailureHandler {

    private static final String ORDERS_FAILED_TOPIC = "orders.failed";

    /** All DLQ topics that may contain failed events from the order pipeline. */
    private static final String[] DLQ_TOPICS = {
            "orders.created.dlq",
            "kitchen.confirmed.dlq",
            "payment.completed.dlq",
            "rider.assigned.dlq",
            "notification.sent.dlq"
    };

    private final EventBus eventBus;
    private final CancelOrderUseCase cancelOrderUseCase;

    public DlqFailureHandler(EventBus eventBus, CancelOrderUseCase cancelOrderUseCase) {
        this.eventBus = eventBus;
        this.cancelOrderUseCase = cancelOrderUseCase;
    }

    public void subscribe() {
        for (String dlqTopic : DLQ_TOPICS) {
            // Unique consumer-group per DLQ so every topic gets its own committed offset
            String consumerGroup = "order-dlq-handler-" + dlqTopic.replace('.', '-');
            eventBus.subscribe(dlqTopic, DlqEventPayload.class,
                    payload -> handle(payload, dlqTopic), consumerGroup);
            System.out.println("[OrderService] DLQ handler subscribed to: " + dlqTopic);
        }
    }

    private void handle(DlqEventPayload payload, String dlqTopic) {
        String orderId = payload.getOrderId();
        if (orderId == null || orderId.isBlank()) {
            System.err.println("[DLQ] Received DLQ message from " + dlqTopic + " with no orderId — skipping.");
            return;
        }

        System.err.println("[DLQ] ⚠ ORDER FAILED — orderId=" + orderId
                + " | source=" + dlqTopic
                + " | All retries exhausted.");

        // 1. Mark the order as cancelled so the read model reflects the failure
        try {
            cancelOrderUseCase.cancelOrder(orderId,
                    "Processing permanently failed on topic: " + dlqTopic);
        } catch (Exception e) {
            // Order may not exist (e.g. the order-service itself failed before persisting)
            System.err.println("[DLQ] Could not cancel order " + orderId + ": " + e.getMessage());
        }

        // 2. Publish OrderFailedEvent so the Notification Service can alert the customer
        OrderFailedEvent failedEvent = new OrderFailedEvent(
                orderId,
                dlqTopic,
                "Order processing permanently failed after maximum retries"
        );
        eventBus.publish(ORDERS_FAILED_TOPIC, failedEvent);
        System.out.println("[DLQ] Published OrderFailedEvent to " + ORDERS_FAILED_TOPIC
                + " for order: " + orderId);
    }
}
