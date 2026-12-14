package com.ticketblitz.orderpayment.dto;

import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.domain.PaymentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderDtos {

    private OrderDtos() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateOrderRequest {
        @NotNull(message = "Event ID is required")
        private UUID eventId;

        @NotBlank(message = "Event name is required")
        private String eventName;

        @NotBlank(message = "Event venue is required")
        private String eventVenue;

        private Instant eventStartTime;

        @NotNull(message = "Payment method is required")
        private PaymentMethod paymentMethod;

        @NotEmpty(message = "At least one seat item is required")
        @Valid
        private List<OrderSeatItemRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderSeatItemRequest {
        @NotBlank(message = "Seat code is required")
        private String seatCode;

        @NotBlank(message = "Tier name is required")
        private String tierName;

        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.00")
        private BigDecimal unitPrice;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemResponse {
        private UUID id;
        private String seatCode;
        private String tierName;
        private BigDecimal unitPrice;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentDetailResponse {
        private UUID paymentId;
        private PaymentMethod paymentMethod;
        private PaymentStatus status;
        private BigDecimal amount;
        private String qrUrl;
        private String bankCode;
        private String bankAccountNumber;
        private String bankAccountName;
        private String transferContent;
        private Instant paidAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderResponse {
        private UUID id;
        private String orderCode;
        private UUID userId;
        private UUID eventId;
        private String eventName;
        private String eventVenue;
        private Instant eventStartTime;
        private OrderStatus status;
        private PaymentMethod paymentMethod;
        private BigDecimal totalAmount;
        private Instant expiresAt;
        private Instant paidAt;
        private Instant createdAt;
        private List<OrderItemResponse> items;
        private PaymentDetailResponse payment;
    }
}
