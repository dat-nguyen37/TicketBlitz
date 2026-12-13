package com.ticketblitz.ticket.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.ticket.dto.CreateEventRequest;
import com.ticketblitz.ticket.dto.EventDetailResponse;
import com.ticketblitz.ticket.dto.SeatTierResponse;
import com.ticketblitz.ticket.dto.UpdateEventRequest;
import com.ticketblitz.ticket.dto.UpdateSeatTierPriceRequest;
import com.ticketblitz.ticket.service.EventService;
import com.ticketblitz.ticket.service.SeatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/events")
@RequiredArgsConstructor
public class AdminEventController {

    private final EventService eventService;
    private final SeatService seatService;

    @PostMapping
    public ApiResponse<EventDetailResponse> create(@Valid @RequestBody CreateEventRequest request) {
        return ApiResponse.ok("Event created", eventService.createEvent(request));
    }

    @PutMapping("/{eventId}")
    public ApiResponse<EventDetailResponse> update(
            @PathVariable UUID eventId, @Valid @RequestBody UpdateEventRequest request) {
        return ApiResponse.ok(eventService.updateEvent(eventId, request));
    }

    @PatchMapping("/{eventId}/tiers/{tierId}/price")
    public ApiResponse<SeatTierResponse> updateTierPrice(
            @PathVariable UUID eventId,
            @PathVariable UUID tierId,
            @Valid @RequestBody UpdateSeatTierPriceRequest request) {
        return ApiResponse.ok(eventService.updateSeatTierPrice(eventId, tierId, request));
    }

    @PostMapping("/{eventId}/seats/sync-cache")
    public ApiResponse<Void> syncCache(@PathVariable UUID eventId) {
        seatService.syncSeatMapCache(eventId);
        return ApiResponse.ok("Seat map cache synced", null);
    }
}
