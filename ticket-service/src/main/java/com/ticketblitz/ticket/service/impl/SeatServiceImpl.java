package com.ticketblitz.ticket.service.impl;

import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.ticket.domain.Event;
import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.dto.HoldSeatsRequest;
import com.ticketblitz.ticket.dto.HoldSeatsResponse;
import com.ticketblitz.ticket.dto.ReleaseSeatsRequest;
import com.ticketblitz.ticket.dto.SeatMapResponse;
import com.ticketblitz.ticket.dto.SeatTierResponse;
import com.ticketblitz.ticket.redis.RedisSeatEngine;
import com.ticketblitz.ticket.redis.RedisSeatKeyHelper;
import com.ticketblitz.ticket.repository.EventRepository;
import com.ticketblitz.ticket.repository.SeatRepository;
import com.ticketblitz.ticket.service.SeatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SeatServiceImpl implements SeatService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final RedisSeatEngine redisSeatEngine;

    @Override
    @Transactional(readOnly = true)
    public SeatMapResponse getEventSeatMap(UUID eventId) {
        Event event = eventRepository.findWithTiersById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));

        // Live statuses from Redis Hash (Memory-First, <1ms)
        Map<String, String> liveStatuses = redisSeatEngine.getLiveSeatStatuses(eventId);

        // Single JOIN query via @EntityGraph(attributePaths = {"seatTier"}) — Zero N+1
        List<Seat> seats = seatRepository.findAllByEventIdOrderByRowLabelAscSeatNumberAsc(eventId);

        int availableCount = 0;
        int lockedCount = 0;
        int soldCount = 0;

        List<SeatMapResponse.SeatItem> seatItems = new ArrayList<>(seats.size());
        for (Seat seat : seats) {
            String rawStatus = liveStatuses.getOrDefault(seat.getSeatCode(), seat.getStatus().name());
            String normalizedStatus;
            String lockedByUserId = null;
            Integer holdRemainingSeconds = null;

            if (RedisSeatKeyHelper.isLockedValue(rawStatus)) {
                normalizedStatus = "LOCKED";
                lockedByUserId = RedisSeatKeyHelper.extractLockedUserId(rawStatus);
                holdRemainingSeconds = redisSeatEngine.getHoldRemainingUiSeconds(eventId, seat.getSeatCode());
                lockedCount++;
            } else if (RedisSeatKeyHelper.STATUS_SOLD.equals(rawStatus)) {
                normalizedStatus = RedisSeatKeyHelper.STATUS_SOLD;
                soldCount++;
            } else if (RedisSeatKeyHelper.STATUS_BLOCKED.equals(rawStatus)) {
                normalizedStatus = RedisSeatKeyHelper.STATUS_BLOCKED;
            } else {
                normalizedStatus = RedisSeatKeyHelper.STATUS_AVAILABLE;
                availableCount++;
            }

            seatItems.add(SeatMapResponse.SeatItem.builder()
                    .id(seat.getId())
                    .seatCode(seat.getSeatCode())
                    .rowLabel(seat.getRowLabel())
                    .seatNumber(seat.getSeatNumber())
                    .tierName(seat.getSeatTier().getName())
                    .colorHex(seat.getSeatTier().getColorHex())
                    .price(seat.getSeatTier().getPrice())
                    .status(normalizedStatus)
                    .lockedByUserId(lockedByUserId)
                    .holdRemainingSeconds(holdRemainingSeconds)
                    .build());
        }

        List<SeatTierResponse> tiers = event.getSeatTiers().stream()
                .map(t -> SeatTierResponse.builder()
                        .id(t.getId())
                        .name(t.getName())
                        .price(t.getPrice())
                        .colorHex(t.getColorHex())
                        .sortOrder(t.getSortOrder())
                        .build())
                .toList();

        return SeatMapResponse.builder()
                .eventId(event.getId())
                .eventTitle(event.getTitle())
                .totalSeats(seats.size())
                .availableCount(availableCount)
                .lockedCount(lockedCount)
                .soldCount(soldCount)
                .tiers(tiers)
                .seats(seatItems)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public HoldSeatsResponse holdSeats(UUID eventId, HoldSeatsRequest request, UUID userId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));

        Instant expiresAt = redisSeatEngine.holdSeats(eventId, request.getSeatCodes(), userId, request.getOrderId());

        List<Seat> heldSeats = seatRepository.findAllByEventIdAndSeatCodeIn(eventId, request.getSeatCodes());
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<HoldSeatsResponse.HeldSeatDetail> details = new ArrayList<>(heldSeats.size());

        for (Seat seat : heldSeats) {
            BigDecimal price = seat.getSeatTier().getPrice();
            totalAmount = totalAmount.add(price);
            details.add(HoldSeatsResponse.HeldSeatDetail.builder()
                    .seatCode(seat.getSeatCode())
                    .tierName(seat.getSeatTier().getName())
                    .price(price)
                    .build());
        }

        return HoldSeatsResponse.builder()
                .eventId(event.getId())
                .eventTitle(event.getTitle())
                .userId(userId)
                .seats(details)
                .totalAmount(totalAmount)
                .holdExpiresAt(expiresAt)
                .uiCountdownSeconds(RedisSeatKeyHelper.UI_COUNTDOWN_SECONDS)
                .build();
    }

    @Override
    public void releaseSeats(UUID eventId, ReleaseSeatsRequest request, UUID userId) {
        redisSeatEngine.releaseSeats(eventId, request.getSeatCodes(), userId, "USER_RELEASED");
    }

    @Override
    @Transactional(readOnly = true)
    public void syncSeatMapCache(UUID eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ResourceNotFoundException("Event", eventId);
        }
        redisSeatEngine.warmEventSeatMap(eventId);
    }
}
