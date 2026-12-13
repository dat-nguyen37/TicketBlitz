package com.ticketblitz.ticket.dto;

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
public class HoldSeatsResponse {

    private UUID eventId;
    private String eventTitle;
    private UUID userId;
    private List<HeldSeatDetail> seats;
    private BigDecimal totalAmount;
    private Instant holdExpiresAt;
    private int uiCountdownSeconds;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HeldSeatDetail {
        private String seatCode;
        private String tierName;
        private BigDecimal price;
    }
}
