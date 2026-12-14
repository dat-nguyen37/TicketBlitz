package com.ticketblitz.orderpayment.service.impl;

import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.dto.SpringPageMapper;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.orderpayment.config.SePayProperties;
import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.OrderItem;
import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.Payment;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.dto.OrderDtos;
import com.ticketblitz.orderpayment.repository.OrderRepository;
import com.ticketblitz.orderpayment.repository.PaymentRepository;
import com.ticketblitz.orderpayment.service.OrderService;
import com.ticketblitz.orderpayment.strategy.PaymentStrategy;
import com.ticketblitz.orderpayment.strategy.PaymentStrategyFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final long ORDER_EXPIRATION_SECONDS = 300L;
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final SecureRandom secureRandom = new SecureRandom();

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentStrategyFactory paymentStrategyFactory;
    private final SePayProperties sePayProperties;

    @Override
    @Transactional
    public OrderDtos.OrderResponse createOrder(UUID userId, OrderDtos.CreateOrderRequest request) {
        BigDecimal totalAmount = request.getItems().stream()
                .map(OrderDtos.OrderSeatItemRequest::getUnitPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = Order.builder()
                .id(UUID.randomUUID())
                .orderCode(generateOrderCode())
                .userId(userId)
                .eventId(request.getEventId())
                .eventName(request.getEventName().trim())
                .eventVenue(request.getEventVenue().trim())
                .eventStartTime(request.getEventStartTime())
                .status(OrderStatus.PENDING)
                .paymentMethod(request.getPaymentMethod())
                .totalAmount(totalAmount)
                .expiresAt(Instant.now().plusSeconds(ORDER_EXPIRATION_SECONDS))
                .items(new ArrayList<>())
                .build();

        for (OrderDtos.OrderSeatItemRequest itemReq : request.getItems()) {
            order.getItems().add(OrderItem.builder()
                    .id(UUID.randomUUID())
                    .order(order)
                    .seatCode(itemReq.getSeatCode().trim())
                    .tierName(itemReq.getTierName().trim())
                    .unitPrice(itemReq.getUnitPrice())
                    .build());
        }

        order = orderRepository.save(order);

        PaymentStrategy strategy = paymentStrategyFactory.getStrategy(request.getPaymentMethod());
        Payment payment = strategy.initiate(order);

        return toOrderResponse(order, payment);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDtos.OrderResponse getOrder(UUID orderId, UUID requesterId, boolean isAdmin) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        enforceAccess(order, requesterId, isAdmin);
        Payment payment = paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()).orElse(null);
        return toOrderResponse(order, payment);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDtos.OrderResponse getOrderByCode(String orderCode, UUID requesterId, boolean isAdmin) {
        Order order = orderRepository.findWithItemsByOrderCode(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderCode));
        enforceAccess(order, requesterId, isAdmin);
        Payment payment = paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()).orElse(null);
        return toOrderResponse(order, payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderDtos.OrderResponse> getUserOrders(UUID userId, int page, int size, String sort) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, parseSort(sort));

        Page<Order> orderPage = orderRepository.findAllByUserId(userId, pageable);
        Page<OrderDtos.OrderResponse> mapped = orderPage.map(order -> toOrderResponse(order, null));
        return SpringPageMapper.toPageResponse(mapped);
    }

    public OrderDtos.OrderResponse toOrderResponse(Order order, Payment payment) {
        List<OrderDtos.OrderItemResponse> itemResponses = order.getItems().stream()
                .map(i -> OrderDtos.OrderItemResponse.builder()
                        .id(i.getId())
                        .seatCode(i.getSeatCode())
                        .tierName(i.getTierName())
                        .unitPrice(i.getUnitPrice())
                        .build())
                .toList();

        OrderDtos.PaymentDetailResponse paymentDetail = null;
        if (payment != null) {
            boolean isSePay = PaymentMethod.SEPAY_QR.equals(payment.getPaymentMethod());
            paymentDetail = OrderDtos.PaymentDetailResponse.builder()
                    .paymentId(payment.getId())
                    .paymentMethod(payment.getPaymentMethod())
                    .status(payment.getStatus())
                    .amount(payment.getAmount())
                    .qrUrl(payment.getQrUrl())
                    .bankCode(isSePay ? sePayProperties.getBankCode() : null)
                    .bankAccountNumber(isSePay ? sePayProperties.getAccountNumber() : null)
                    .bankAccountName(isSePay ? sePayProperties.getAccountName() : null)
                    .transferContent(payment.getTransferContent())
                    .paidAt(payment.getPaidAt())
                    .build();
        }

        return OrderDtos.OrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .userId(order.getUserId())
                .eventId(order.getEventId())
                .eventName(order.getEventName())
                .eventVenue(order.getEventVenue())
                .eventStartTime(order.getEventStartTime())
                .status(order.getStatus())
                .paymentMethod(order.getPaymentMethod())
                .totalAmount(order.getTotalAmount())
                .expiresAt(order.getExpiresAt())
                .paidAt(order.getPaidAt())
                .createdAt(order.getCreatedAt())
                .items(itemResponses)
                .payment(paymentDetail)
                .build();
    }

    private void enforceAccess(Order order, UUID requesterId, boolean isAdmin) {
        if (!isAdmin && !order.getUserId().equals(requesterId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "You do not have access to this order");
        }
    }

    private String generateOrderCode() {
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            sb.append(CODE_CHARS.charAt(secureRandom.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    private Sort parseSort(String sort) {
        if (!StringUtils.hasText(sort)) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sort.split(",");
        String property = parts[0].trim();
        List<String> allowed = List.of("createdAt", "totalAmount", "status");
        if (!allowed.contains(property)) {
            property = "createdAt";
        }
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
