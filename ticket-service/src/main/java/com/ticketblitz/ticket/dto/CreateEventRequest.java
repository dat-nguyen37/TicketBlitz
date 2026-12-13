package com.ticketblitz.ticket.dto;

import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEventRequest {

    @NotBlank(message = "Event title is required")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    @NotNull(message = "Category is required")
    private EventCategory category;

    @NotNull(message = "Status is required")
    private EventStatus status;

    @NotBlank(message = "Venue is required")
    private String venue;

    @NotBlank(message = "City is required")
    private String city;

    @NotBlank(message = "Banner URL is required")
    private String bannerUrl;

    @NotBlank(message = "Organizer is required")
    private String organizer;

    @NotNull(message = "Start time is required")
    private Instant startTime;

    @NotNull(message = "End time is required")
    private Instant endTime;

    @NotEmpty(message = "At least one seat tier is required")
    @Valid
    private List<SeatTierCreateItem> tiers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeatTierCreateItem {
        @NotBlank
        private String name;

        @NotNull
        @DecimalMin(value = "0.00")
        private BigDecimal price;

        @NotBlank
        private String colorHex;

        @NotBlank
        private String rowLabel;

        @Min(1)
        private int seatCount;
    }
}
