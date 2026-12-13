package com.ticketblitz.ticket.service;

import com.ticketblitz.common.event.OrderPaidPayload;
import com.ticketblitz.common.event.TicketIssuedPayload;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.ticket.domain.Event;
import com.ticketblitz.ticket.domain.ProcessedEvent;
import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.repository.EventRepository;
import com.ticketblitz.ticket.repository.ProcessedEventRepository;
import com.ticketblitz.ticket.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TicketIssuanceService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final ProcessedEventRepository processedEventRepository;

    @Transactional
    public TicketIssuedPayload commitSeatsSold(String kafkaEventId, String eventType, OrderPaidPayload payload) {
        if (processedEventRepository.existsByEventId(kafkaEventId)) {
            return null;
        }

        Event event = eventRepository.findById(payload.getEventId())
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND,
                        "Event not found: " + payload.getEventId()));

        List<String> requestedCodes = payload.getSeatCodes();
        List<Seat> seats = seatRepository.findAllByEventIdAndSeatCodeIn(payload.getEventId(), requestedCodes);
        Map<String, Seat> seatByCode = seats.stream()
                .collect(Collectors.toMap(Seat::getSeatCode, Function.identity()));

        Instant now = Instant.now();
        List<TicketIssuedPayload.IssuedSeatDetail> issuedDetails = new ArrayList<>(requestedCodes.size());

        for (String seatCode : requestedCodes) {
            Seat seat = seatByCode.get(seatCode);
            if (seat == null) {
                throw new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND,
                        "Seat " + seatCode + " not found for event " + payload.getEventId());
            }

            // Atomic conditional UPDATE (AGENT.md Section 2.4)
            int updated = seatRepository.markSeatSoldAtomically(
                    payload.getEventId(),
                    seatCode,
                    payload.getUserId(),
                    now);

            if (updated != 1) {
                throw new BusinessException(
                        ErrorCode.SEAT_ALREADY_SOLD,
                        "Seat " + seatCode + " is no longer available and could not be issued");
            }

            issuedDetails.add(TicketIssuedPayload.IssuedSeatDetail.builder()
                    .seatCode(seat.getSeatCode())
                    .tierName(seat.getSeatTier().getName())
                    .price(seat.getSeatTier().getPrice())
                    .build());
        }

        eventRepository.decrementAvailableSeats(payload.getEventId(), requestedCodes.size());

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(kafkaEventId)
                .eventType(eventType)
                .build());

        return TicketIssuedPayload.builder()
                .orderId(payload.getOrderId())
                .orderCode(payload.getOrderCode())
                .userId(payload.getUserId())
                .eventId(event.getId())
                .eventName(event.getTitle())
                .venue(event.getVenue())
                .eventStartTime(event.getStartTime())
                .tickets(issuedDetails)
                .build();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedEventProcessed(String kafkaEventId, String eventType) {
        if (!processedEventRepository.existsByEventId(kafkaEventId)) {
            processedEventRepository.save(ProcessedEvent.builder()
                    .eventId(kafkaEventId)
                    .eventType(eventType)
                    .build());
        }
    }
}
