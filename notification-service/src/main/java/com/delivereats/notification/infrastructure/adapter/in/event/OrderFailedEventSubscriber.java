package com.delivereats.notification.infrastructure.adapter.in.event;

import com.delivereats.notification.application.dto.NotificationRequest;
import com.delivereats.notification.domain.event.OrderFailedEvent;
import com.delivereats.notification.domain.port.in.SendNotificationUseCase;
import com.delivereats.shared.infrastructure.messaging.EventBus;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Subscribes to {@code orders.failed} — the topic populated by the Order
 * Service's DLQ handler whenever an order cannot be processed after all
 * retries are exhausted.
 *
 * <p>Sends an {@code ORDER_CANCELLED} notification to the customer so they
 * are informed immediately rather than waiting indefinitely.
 *
 * <p>The subscriber is <b>idempotent</b>: a set of already-processed order
 * IDs prevents double-notification if Kafka re-delivers the same event (e.g.
 * after a crash before the offset was committed).
 */
public class OrderFailedEventSubscriber {

    private static final String TOPIC = "orders.failed";
    private static final String CONSUMER_GROUP = "notification-orders-failed-group";

    private final EventBus eventBus;
    private final SendNotificationUseCase sendNotificationUseCase;

    /** In-process idempotency guard — prevents duplicate customer notifications. */
    private final Set<String> processedOrderIds = ConcurrentHashMap.newKeySet();

    public OrderFailedEventSubscriber(EventBus eventBus, SendNotificationUseCase sendNotificationUseCase) {
        this.eventBus = eventBus;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    public void subscribe() {
        eventBus.subscribe(TOPIC, OrderFailedEvent.class, this::handle, CONSUMER_GROUP);
        System.out.println("[NotificationService] Subscribed to topic: " + TOPIC);
    }

    private void handle(OrderFailedEvent event) {
        if (processedOrderIds.contains(event.orderId())) {
            System.out.println("[NotificationService][Idempotency] Failure notification for order "
                    + event.orderId() + " already sent — skipping duplicate.");
            return;
        }

        System.out.println("[NotificationService] ⚠ Sending failure notification for order: "
                + event.orderId() + " (failed at: " + event.failedTopic() + ")");

        NotificationRequest request = new NotificationRequest(
                event.orderId(),
                "ORDER_CANCELLED",
                "customer",
                "We're sorry — your order could not be completed. Our team has been notified. "
                        + "Reason: " + event.reason()
        );
        sendNotificationUseCase.sendNotification(request);

        processedOrderIds.add(event.orderId());
        System.out.println("[NotificationService] Failure notification sent for order: " + event.orderId());
    }
}
