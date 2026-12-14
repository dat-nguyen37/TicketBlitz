package com.ticketblitz.orderpayment.strategy;

import java.math.BigDecimal;
import java.util.UUID;

public interface RefundStrategy {

    BigDecimal refundToUser(UUID userId, UUID orderId, String orderCode, BigDecimal amount, String reason);
}
