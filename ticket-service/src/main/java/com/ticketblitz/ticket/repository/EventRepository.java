package com.ticketblitz.ticket.repository;

import com.ticketblitz.ticket.domain.Event;
import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import com.ticketblitz.ticket.dto.EventSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

    /**
     * JPQL Constructor Projection for homepage/discovery cards (AGENT.md Section 2.4).
     * Selects only card fields — Zero N+1 queries.
     */
    @Query("""
            SELECT new com.ticketblitz.ticket.dto.EventSummaryResponse(
                e.id,
                e.title,
                e.slug,
                e.category,
                e.status,
                e.venue,
                e.city,
                e.bannerUrl,
                e.startTime,
                e.minPrice,
                e.totalSeats,
                e.availableSeats
            )
            FROM Event e
            WHERE (:category IS NULL OR e.category = :category)
              AND (:status IS NULL OR e.status = :status)
              AND (:searchPattern = ''
                   OR LOWER(e.title) LIKE :searchPattern
                   OR LOWER(e.venue) LIKE :searchPattern
                   OR LOWER(e.city) LIKE :searchPattern)
            """)
    Page<EventSummaryResponse> findEventSummaries(
            @Param("category") EventCategory category,
            @Param("status") EventStatus status,
            @Param("searchPattern") String searchPattern,
            Pageable pageable);

    @EntityGraph(attributePaths = {"seatTiers"})
    Optional<Event> findWithTiersById(UUID id);

    @EntityGraph(attributePaths = {"seatTiers"})
    Optional<Event> findWithTiersBySlug(String slug);

    boolean existsBySlug(String slug);

    @Query("SELECT e.id FROM Event e")
    List<UUID> findAllEventIds();

    @Modifying
    @Query("""
            UPDATE Event e
            SET e.availableSeats = CASE WHEN e.availableSeats >= :count THEN e.availableSeats - :count ELSE 0 END,
                e.status = CASE WHEN e.availableSeats <= :count THEN com.ticketblitz.ticket.domain.EventStatus.SOLD_OUT ELSE e.status END,
                e.version = e.version + 1
            WHERE e.id = :eventId
            """)
    int decrementAvailableSeats(@Param("eventId") UUID eventId, @Param("count") int count);
}
