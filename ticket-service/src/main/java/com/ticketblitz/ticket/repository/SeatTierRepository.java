package com.ticketblitz.ticket.repository;

import com.ticketblitz.ticket.domain.SeatTier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SeatTierRepository extends JpaRepository<SeatTier, UUID> {

    List<SeatTier> findAllByEventIdOrderBySortOrderAsc(UUID eventId);
}
