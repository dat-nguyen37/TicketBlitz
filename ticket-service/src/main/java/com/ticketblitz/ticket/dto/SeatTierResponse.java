package com.ticketblitz.ticket.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeatTierResponse {

    private UUID id;
    private String name;
    private BigDecimal price;
    private String colorHex;
    private int sortOrder;
}
