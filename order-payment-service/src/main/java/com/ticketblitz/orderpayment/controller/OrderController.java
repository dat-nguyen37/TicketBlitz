package com.ticketblitz.orderpayment.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.orderpayment.dto.OrderDtos;
import com.ticketblitz.orderpayment.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderDtos.OrderResponse> createOrder(
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @Valid @RequestBody OrderDtos.CreateOrderRequest request) {
        return ApiResponse.ok("Order created", orderService.createOrder(userId, request));
    }

    @GetMapping
    public ApiResponse<PageResponse<OrderDtos.OrderResponse>> listOrders(
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(orderService.getUserOrders(userId, page, size, sort));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<OrderDtos.OrderResponse> getOrder(
            @PathVariable UUID orderId,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @RequestHeader(value = TraceConstants.USER_ROLE_HEADER, required = false) String role) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role);
        return ApiResponse.ok(orderService.getOrder(orderId, userId, isAdmin));
    }

    @GetMapping("/code/{orderCode}")
    public ApiResponse<OrderDtos.OrderResponse> getOrderByCode(
            @PathVariable String orderCode,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @RequestHeader(value = TraceConstants.USER_ROLE_HEADER, required = false) String role) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role);
        return ApiResponse.ok(orderService.getOrderByCode(orderCode, userId, isAdmin));
    }
}
