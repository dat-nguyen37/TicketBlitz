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
public class TicketIssuedPayload {

    private UUID orderId;
    private String orderCode;
    private UUID userId;
    private UUID eventId;
    private String eventName;
    private String venue;
    private Instant eventStartTime;
    private List<IssuedSeatDetail> tickets;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IssuedSeatDetail {
        private String seatCode;
        private String tierName;
        private BigDecimal price;
    }
}
