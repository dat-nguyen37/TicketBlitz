package com.ticketblitz.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRefundedPayload {

    private UUID orderId;
    private String orderCode;
    private UUID userId;
    private BigDecimal refundAmount;
    private BigDecimal walletBalanceAfter;
    private String reason;
    private Instant refundedAt;
}
