package com.ticketblitz.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderPaidPayload {

    private UUID orderId;
    private String orderCode;
    private UUID userId;
    private UUID eventId;
    private String eventName;
    private List<String> seatCodes;
    private BigDecimal totalAmount;
    private String paymentMethod;
    private Instant paidAt;
}
