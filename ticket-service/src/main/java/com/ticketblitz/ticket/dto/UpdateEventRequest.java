package com.ticketblitz.ticket.dto;

import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEventRequest {

    private String title;
    private String description;
    private EventCategory category;
    private EventStatus status;
    private String venue;
    private String city;
    private String bannerUrl;
    private String organizer;
    private Instant startTime;
    private Instant endTime;

    @DecimalMin(value = "0.00")
    private BigDecimal minPrice;
}
