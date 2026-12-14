package com.ticketblitz.orderpayment.service;

import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.orderpayment.dto.OrderDtos;

import java.util.UUID;

public interface OrderService {

    OrderDtos.OrderResponse createOrder(UUID userId, OrderDtos.CreateOrderRequest request);

    OrderDtos.OrderResponse getOrder(UUID orderId, UUID requesterId, boolean isAdmin);

    OrderDtos.OrderResponse getOrderByCode(String orderCode, UUID requesterId, boolean isAdmin);

    PageResponse<OrderDtos.OrderResponse> getUserOrders(UUID userId, int page, int size, String sort);
}
