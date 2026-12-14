package com.ticketblitz.orderpayment.service.impl;

import com.ticketblitz.common.event.OrderPaidPayload;
import com.ticketblitz.common.event.PaymentRefundedPayload;
import com.ticketblitz.common.event.TicketFailedPayload;
import com.ticketblitz.common.event.TicketIssuedPayload;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.orderpayment.config.SePayProperties;
import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.OrderItem;
import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.Payment;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.domain.PaymentStatus;
import com.ticketblitz.orderpayment.domain.ProcessedEvent;
import com.ticketblitz.orderpayment.dto.OrderDtos;
import com.ticketblitz.orderpayment.dto.PaymentDtos;
import com.ticketblitz.orderpayment.kafka.OrderEventPublisher;
import com.ticketblitz.orderpayment.repository.OrderRepository;
import com.ticketblitz.orderpayment.repository.PaymentRepository;
import com.ticketblitz.orderpayment.repository.ProcessedEventRepository;
import com.ticketblitz.orderpayment.service.PaymentService;
import com.ticketblitz.orderpayment.strategy.RefundStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final Pattern ORDER_CODE_PATTERN = Pattern.compile("TB([A-Z0-9]{6,20})");

    private final SePayProperties sePayProperties;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OrderEventPublisher orderEventPublisher;
    private final RefundStrategy refundStrategy;
    private final OrderServiceImpl orderServiceImpl;

    @Override
    @Transactional
    public PaymentDtos.SePayWebhookResponse handleSePayWebhook(
            String authorizationHeader,
            String idempotencyKeyHeader,
            PaymentDtos.SePayWebhookRequest request) {

        verifyWebhookApiKey(authorizationHeader);

        if (request == null || (!"in".equalsIgnoreCase(request.getTransferType()) && request.getTransferType() != null)) {
            return PaymentDtos.SePayWebhookResponse.builder()
                    .processed(false)
                    .status("IGNORED")
                    .message("Ignored non-incoming bank transfer")
                    .build();
        }

        String idempotencyKey = resolveWebhookIdempotencyKey(idempotencyKeyHeader, request);
        if (paymentRepository.existsByIdempotencyKey(idempotencyKey)) {
            log.info("Skipping duplicate SePay webhook [idempotencyKey={}]", idempotencyKey);
            return PaymentDtos.SePayWebhookResponse.builder()
                    .processed(true)
                    .status("DUPLICATE")
                    .message("Webhook already processed")
                    .build();
        }

        String orderCode = extractOrderCode(request);
        if (!StringUtils.hasText(orderCode)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Could not extract TB{orderCode} from transfer content");
        }

        Order order = orderRepository.findWithItemsByOrderCode(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderCode));

        if (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.ISSUED) {
            return PaymentDtos.SePayWebhookResponse.builder()
                    .processed(true)
                    .orderCode(orderCode)
                    .status(order.getStatus().name())
                    .message("Order already paid")
                    .build();
        }

        if (request.getTransferAmount() == null || request.getTransferAmount().compareTo(order.getTotalAmount()) < 0) {
            throw new BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "Transfer amount is less than order total for order " + orderCode);
        }

        String externalTxId = request.getReferenceCode() != null
                ? request.getReferenceCode()
                : (request.getId() != null ? String.valueOf(request.getId()) : idempotencyKey);

        completeOrderPayment(order, idempotencyKey, externalTxId);

        return PaymentDtos.SePayWebhookResponse.builder()
                .processed(true)
                .orderCode(orderCode)
                .status(OrderStatus.PAID.name())
                .message("Payment confirmed and order.paid emitted")
                .build();
    }

    @Override
    @Transactional
    public OrderDtos.OrderResponse confirmSePaySandbox(UUID orderId, UUID userId) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "You do not own this order");
        }
        if (order.getPaymentMethod() != PaymentMethod.SEPAY_QR) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Order is not a SePay VietQR order");
        }

        Payment payment;
        if (order.getStatus() == OrderStatus.PENDING) {
            String key = "SEPAY_SANDBOX:" + order.getId();
            payment = completeOrderPayment(order, key, "SANDBOX-" + order.getOrderCode());
        } else {
            payment = paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()).orElse(null);
        }

        return orderServiceImpl.toOrderResponse(order, payment);
    }

    @Override
    @Transactional
    public void handleTicketFailed(String kafkaEventId, String eventType, TicketFailedPayload payload) {
        if (processedEventRepository.existsByEventId(kafkaEventId)) {
            log.info("Skipping duplicate ticket.failed event [eventId={}]", kafkaEventId);
            return;
        }

        Order order = orderRepository.findWithItemsById(payload.getOrderId()).orElse(null);
        BigDecimal refundAmount = payload.getRefundAmount();
        if (order != null) {
            if (refundAmount == null) {
                refundAmount = order.getTotalAmount();
            }
            order.setStatus(OrderStatus.REFUNDED);
            orderRepository.save(order);

            paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()).ifPresent(p -> {
                p.setStatus(PaymentStatus.REFUNDED);
                paymentRepository.save(p);
            });
        }

        BigDecimal balanceAfter = refundStrategy.refundToUser(
                payload.getUserId(),
                payload.getOrderId(),
                payload.getOrderCode(),
                refundAmount,
                payload.getReason());

        processedEventRepository.save(ProcessedEvent.builder()
                .id(UUID.randomUUID())
                .eventId(kafkaEventId)
                .eventType(eventType)
                .build());

        orderEventPublisher.publishPaymentRefunded(PaymentRefundedPayload.builder()
                .orderId(payload.getOrderId())
                .orderCode(payload.getOrderCode())
                .userId(payload.getUserId())
                .refundAmount(refundAmount)
                .walletBalanceAfter(balanceAfter)
                .reason(payload.getReason())
                .refundedAt(Instant.now())
                .build());
    }

    @Override
    @Transactional
    public void handleTicketIssued(String kafkaEventId, String eventType, TicketIssuedPayload payload) {
        if (processedEventRepository.existsByEventId(kafkaEventId)) {
            log.info("Skipping duplicate ticket.issued event [eventId={}]", kafkaEventId);
            return;
        }

        orderRepository.findById(payload.getOrderId()).ifPresent(order -> {
            if (order.getStatus() == OrderStatus.PAID) {
                order.setStatus(OrderStatus.ISSUED);
                orderRepository.save(order);
            }
        });

        processedEventRepository.save(ProcessedEvent.builder()
                .id(UUID.randomUUID())
                .eventId(kafkaEventId)
                .eventType(eventType)
                .build());
    }

    private Payment completeOrderPayment(Order order, String idempotencyKey, String externalTxId) {
        Instant now = Instant.now();
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(now);
        orderRepository.save(order);

        Payment payment = paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId())
                .map(existing -> {
                    existing.setStatus(PaymentStatus.SUCCESS);
                    existing.setIdempotencyKey(idempotencyKey);
                    existing.setExternalTxId(externalTxId);
                    existing.setPaidAt(now);
                    return paymentRepository.save(existing);
                })
                .orElseGet(() -> paymentRepository.save(Payment.builder()
                        .id(UUID.randomUUID())
                        .order(order)
                        .userId(order.getUserId())
                        .paymentMethod(PaymentMethod.SEPAY_QR)
                        .amount(order.getTotalAmount())
                        .status(PaymentStatus.SUCCESS)
                        .idempotencyKey(idempotencyKey)
                        .externalTxId(externalTxId)
                        .transferContent("TB" + order.getOrderCode())
                        .paidAt(now)
                        .build()));

        List<String> seatCodes = order.getItems().stream()
                .map(OrderItem::getSeatCode)
                .toList();

        orderEventPublisher.publishOrderPaid(OrderPaidPayload.builder()
                .orderId(order.getId())
                .orderCode(order.getOrderCode())
                .userId(order.getUserId())
                .eventId(order.getEventId())
                .eventName(order.getEventName())
                .seatCodes(seatCodes)
                .totalAmount(order.getTotalAmount())
                .paymentMethod(PaymentMethod.SEPAY_QR.name())
                .paidAt(now)
                .build());

        return payment;
    }

    private void verifyWebhookApiKey(String authorizationHeader) {
        String expected = sePayProperties.getWebhookApiKey();
        if (!StringUtils.hasText(authorizationHeader)) {
            throw new BusinessException(ErrorCode.INVALID_WEBHOOK_SIGNATURE, "Missing SePay Authorization header");
        }
        String token = authorizationHeader.trim();
        if (token.toLowerCase(Locale.ROOT).startsWith("apikey ")) {
            token = token.substring("apikey ".length()).trim();
        } else if (token.toLowerCase(Locale.ROOT).startsWith("bearer ")) {
            token = token.substring("bearer ".length()).trim();
        }
        if (!expected.equals(token)) {
            throw new BusinessException(ErrorCode.INVALID_WEBHOOK_SIGNATURE, "Invalid SePay webhook API key");
        }
    }

    private String resolveWebhookIdempotencyKey(String headerKey, PaymentDtos.SePayWebhookRequest request) {
        if (StringUtils.hasText(headerKey)) {
            return "SEPAY_WH:" + headerKey.trim();
        }
        if (request.getId() != null) {
            return "SEPAY_TX:" + request.getId();
        }
        if (StringUtils.hasText(request.getReferenceCode())) {
            return "SEPAY_REF:" + request.getReferenceCode().trim();
        }
        return "SEPAY_AUTO:" + UUID.randomUUID();
    }

    private String extractOrderCode(PaymentDtos.SePayWebhookRequest request) {
        String[] candidates = {request.getCode(), request.getContent(), request.getDescription()};
        for (String candidate : candidates) {
            if (!StringUtils.hasText(candidate)) {
                continue;
            }
            Matcher matcher = ORDER_CODE_PATTERN.matcher(candidate.toUpperCase(Locale.ROOT));
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return null;
    }
}
