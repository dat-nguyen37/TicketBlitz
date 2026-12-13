package com.ticketblitz.ticket.service;

import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import com.ticketblitz.ticket.dto.CreateEventRequest;
import com.ticketblitz.ticket.dto.EventDetailResponse;
import com.ticketblitz.ticket.dto.EventSummaryResponse;
import com.ticketblitz.ticket.dto.SeatTierResponse;
import com.ticketblitz.ticket.dto.UpdateEventRequest;
import com.ticketblitz.ticket.dto.UpdateSeatTierPriceRequest;

import java.util.UUID;

public interface EventService {

    PageResponse<EventSummaryResponse> getEvents(
            EventCategory category,
            EventStatus status,
            String search,
            int page,
            int size,
            String sort);

    EventDetailResponse getEventDetail(UUID eventId);

    EventDetailResponse getEventDetailBySlug(String slug);

    EventDetailResponse createEvent(CreateEventRequest request);

    EventDetailResponse updateEvent(UUID eventId, UpdateEventRequest request);

    SeatTierResponse updateSeatTierPrice(UUID eventId, UUID tierId, UpdateSeatTierPriceRequest request);
}
