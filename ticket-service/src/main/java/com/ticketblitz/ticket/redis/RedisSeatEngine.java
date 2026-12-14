package com.ticketblitz.ticket.redis;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface RedisSeatEngine {

    Map<String, String> warmEventSeatMap(UUID eventId);

    Map<String, String> getLiveSeatStatuses(UUID eventId);

    Instant holdSeats(UUID eventId, List<String> seatCodes, UUID userId, UUID orderId);

    void releaseSeats(UUID eventId, List<String> seatCodes, UUID userId, String reason);

    void markSeatsSoldInCache(UUID eventId, List<String> seatCodes);

    boolean isSeatCurrentlyHeld(UUID eventId, String seatCode);

    boolean hasAnyHeldSeat(UUID eventId, List<String> seatCodes);

    int getHoldRemainingUiSeconds(UUID eventId, String seatCode);

    void handleHoldExpired(UUID eventId, String seatCode);
}
