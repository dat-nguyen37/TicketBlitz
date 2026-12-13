package com.ticketblitz.ticket.controller;

import com.ticketblitz.common.dto.ApiResponse;
import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import com.ticketblitz.ticket.dto.EventDetailResponse;
import com.ticketblitz.ticket.dto.EventSummaryResponse;
import com.ticketblitz.ticket.dto.HoldSeatsRequest;
import com.ticketblitz.ticket.dto.HoldSeatsResponse;
import com.ticketblitz.ticket.dto.ReleaseSeatsRequest;
import com.ticketblitz.ticket.dto.SeatMapResponse;
import com.ticketblitz.ticket.service.EventService;
import com.ticketblitz.ticket.service.SeatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final SeatService seatService;

    @GetMapping
    public ApiResponse<PageResponse<EventSummaryResponse>> list(
            @RequestParam(required = false) EventCategory category,
            @RequestParam(required = false) EventStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(eventService.getEvents(category, status, search, page, size, sort));
    }

    @GetMapping("/{eventId}")
    public ApiResponse<EventDetailResponse> detail(@PathVariable UUID eventId) {
        return ApiResponse.ok(eventService.getEventDetail(eventId));
    }

    @GetMapping("/slug/{slug}")
    public ApiResponse<EventDetailResponse> detailBySlug(@PathVariable String slug) {
        return ApiResponse.ok(eventService.getEventDetailBySlug(slug));
    }

    @GetMapping("/{eventId}/seats")
    public ApiResponse<SeatMapResponse> seatMap(@PathVariable UUID eventId) {
        return ApiResponse.ok(seatService.getEventSeatMap(eventId));
    }

    @PostMapping("/{eventId}/seats/hold")
    public ApiResponse<HoldSeatsResponse> hold(
            @PathVariable UUID eventId,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @Valid @RequestBody HoldSeatsRequest request) {
        return ApiResponse.ok("Seats held", seatService.holdSeats(eventId, request, userId));
    }

    @PostMapping("/{eventId}/seats/release")
    public ApiResponse<Void> release(
            @PathVariable UUID eventId,
            @RequestHeader(TraceConstants.USER_ID_HEADER) UUID userId,
            @Valid @RequestBody ReleaseSeatsRequest request) {
        seatService.releaseSeats(eventId, request, userId);
        return ApiResponse.ok("Seats released", null);
    }
}
