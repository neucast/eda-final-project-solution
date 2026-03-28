package com.delivereats.payment.application.dto;

public record AssignRiderRequest(String orderId, String restaurantAddress, String paymentId, double amount, String transactionId) {
}
