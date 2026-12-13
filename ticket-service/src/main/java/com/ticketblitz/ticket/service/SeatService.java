package com.ticketblitz.ticket.service;

import com.ticketblitz.ticket.dto.HoldSeatsRequest;
import com.ticketblitz.ticket.dto.HoldSeatsResponse;
import com.ticketblitz.ticket.dto.ReleaseSeatsRequest;
import com.ticketblitz.ticket.dto.SeatMapResponse;

import java.util.UUID;

public interface SeatService {

    SeatMapResponse getEventSeatMap(UUID eventId);

    HoldSeatsResponse holdSeats(UUID eventId, HoldSeatsRequest request, UUID userId);

    void releaseSeats(UUID eventId, ReleaseSeatsRequest request, UUID userId);

    void syncSeatMapCache(UUID eventId);
}
