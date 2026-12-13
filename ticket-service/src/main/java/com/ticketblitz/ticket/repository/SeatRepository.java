package com.ticketblitz.ticket.repository;

import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.domain.SeatStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SeatRepository extends JpaRepository<Seat, UUID> {

    /**
     * Loads all seats for an event along with their SeatTier in a single JOIN query (Zero N+1).
     */
    @EntityGraph(attributePaths = {"seatTier"})
    List<Seat> findAllByEventIdOrderByRowLabelAscSeatNumberAsc(UUID eventId);

    @EntityGraph(attributePaths = {"seatTier"})
    List<Seat> findAllByEventIdAndSeatCodeIn(UUID eventId, Collection<String> seatCodes);

    List<Seat> findAllBySeatTierId(UUID seatTierId);

    long countByEventIdAndStatus(UUID eventId, SeatStatus status);

    /**
     * Atomic Conditional Update at the end of the Saga flow (AGENT.md Section 2.4).
     * Guarantees no double-selling even under concurrent payment callbacks.
     */
    @Modifying
    @Query("""
            UPDATE Seat s
            SET s.status = com.ticketblitz.ticket.domain.SeatStatus.SOLD,
                s.soldToUserId = :userId,
                s.version = s.version + 1,
                s.updatedAt = :now
            WHERE s.event.id = :eventId
              AND s.seatCode = :seatCode
              AND s.status = com.ticketblitz.ticket.domain.SeatStatus.AVAILABLE
            """)
    int markSeatSoldAtomically(
            @Param("eventId") UUID eventId,
            @Param("seatCode") String seatCode,
            @Param("userId") UUID userId,
            @Param("now") Instant now);
}
