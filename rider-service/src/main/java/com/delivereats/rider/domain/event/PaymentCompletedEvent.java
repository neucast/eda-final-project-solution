package com.delivereats.rider.domain.event;

/**
 * Local representation of the upstream PaymentCompletedEvent consumed from the 'payment.completed' topic.
 * Field names match the JSON published by the Payment Service.
 */
public record PaymentCompletedEvent(
        String orderId,
        String paymentId,
        double amount,
        String transactionId
) {
}
