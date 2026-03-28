package com.delivereats.order.application.service;

import com.delivereats.order.application.dto.*;
import com.delivereats.order.domain.exception.OrderNotFoundException;
import com.delivereats.order.domain.model.Order;
import com.delivereats.order.domain.model.OrderItem;
import com.delivereats.order.domain.model.OrderStatus;
import com.delivereats.order.domain.port.in.CancelOrderUseCase;
import com.delivereats.order.domain.port.in.CreateOrderUseCase;
import com.delivereats.order.domain.port.in.GetOrderStatusUseCase;
import com.delivereats.order.domain.port.out.KitchenPort;
import com.delivereats.order.domain.port.out.OrderRepositoryPort;

import java.util.List;

public class OrderApplicationService implements CreateOrderUseCase, GetOrderStatusUseCase, CancelOrderUseCase {

    private final OrderRepositoryPort orderRepository;
    private final KitchenPort kitchenPort;

    public OrderApplicationService(OrderRepositoryPort orderRepository, KitchenPort kitchenPort) {
        this.orderRepository = orderRepository;
        this.kitchenPort = kitchenPort;
    }

    @Override
    public OrderResponse createOrder(CreateOrderRequest request) {
        List<OrderItem> items = request.items().stream()
                .map(dto -> new OrderItem(dto.productName(), dto.price(), dto.quantity()))
                .toList();

        Order order = new Order("customer-1", request.customerName(), request.restaurantName(), items);
        orderRepository.save(order);

        System.out.println("[OrderService] Order " + order.getId() + " created. Publishing OrderCreatedEvent (ASYNC)...");

        // ── Publish OrderCreatedEvent — returns immediately ──
        KitchenConfirmationRequest kitchenRequest = new KitchenConfirmationRequest(
                order.getId(), request.items(), request.restaurantName(),
                request.customerName(), order.getTotalAmount()
        );
        kitchenPort.requestConfirmation(kitchenRequest);

        return new OrderResponse(
                order.getId(),
                order.getStatus().name(),
                order.getTotalAmount(),
                "Order accepted. Processing asynchronously."
        );
    }

    @Override
    public OrderStatusDto getOrderStatus(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        return new OrderStatusDto(
                order.getId(),
                order.getCustomerName(),
                order.getRestaurantName(),
                order.getStatus().name(),
                order.getTotalAmount(),
                null, null, null, null
        );
    }

    @Override
    public void cancelOrder(String orderId, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        order.updateStatus(OrderStatus.CANCELLED);
        orderRepository.updateStatus(orderId, OrderStatus.CANCELLED);
        System.out.println("[OrderService] Order " + orderId + " cancelled. Reason: " + reason);
    }
}
