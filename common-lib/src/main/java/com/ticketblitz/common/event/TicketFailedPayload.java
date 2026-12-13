package com.ticketblitz.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketFailedPayload {

    private UUID orderId;
    private String orderCode;
    private UUID userId;
    private UUID eventId;
    private List<String> seatCodes;
    private BigDecimal refundAmount;
    private String reason;
}
