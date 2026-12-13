package com.ticketblitz.ticket.dto;

import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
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
public class EventDetailResponse {

    private UUID id;
    private String title;
    private String slug;
    private String description;
    private EventCategory category;
    private EventStatus status;
    private String venue;
    private String city;
    private String bannerUrl;
    private String organizer;
    private Instant startTime;
    private Instant endTime;
    private BigDecimal minPrice;
    private int totalSeats;
    private int availableSeats;
    private List<SeatTierResponse> seatTiers;
}
