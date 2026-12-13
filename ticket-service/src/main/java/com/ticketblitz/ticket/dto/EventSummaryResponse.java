package com.ticketblitz.ticket.dto;

import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Lightweight projection for homepage & discovery event cards (JPQL Constructor Projection).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventSummaryResponse {

    private UUID id;
    private String title;
    private String slug;
    private EventCategory category;
    private EventStatus status;
    private String venue;
    private String city;
    private String bannerUrl;
    private Instant startTime;
    private BigDecimal minPrice;
    private int totalSeats;
    private int availableSeats;
}
