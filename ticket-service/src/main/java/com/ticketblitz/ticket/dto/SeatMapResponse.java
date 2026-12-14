package com.ticketblitz.ticket.dto;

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
public class SeatMapResponse {

    private UUID eventId;
    private String eventTitle;
    private int totalSeats;
    private int availableCount;
    private int lockedCount;
    private int soldCount;
    private List<SeatTierResponse> tiers;
    private List<SeatItem> seats;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeatItem {
        private UUID id;
        private String seatCode;
        private String rowLabel;
        private int seatNumber;
        private String tierName;
        private String colorHex;
        private BigDecimal price;
        /**
         * Live status from Redis Hash: AVAILABLE, LOCKED, SOLD, BLOCKED
         */
        private String status;
        /**
         * Present only when status == LOCKED
         */
        private String lockedByUserId;
        /**
         * Remaining UI countdown seconds derived from real Redis hold key TTL (present only when status == LOCKED)
         */
        private Integer holdRemainingSeconds;
    }
}
