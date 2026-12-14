package com.ticketblitz.ticket.repository;

import com.ticketblitz.ticket.domain.Event;
import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.domain.SeatStatus;
import com.ticketblitz.ticket.domain.SeatTier;
import com.ticketblitz.ticket.dto.EventSummaryResponse;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies Phase 6 Zero N+1 policy via Hibernate Statistics & atomic conditional seat UPDATE.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "ticketblitz.seed.enabled=false",
        "ticketblitz.redis.warm-on-startup=false"
})
class EventAndSeatZeroNPlusOneTest {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private SeatTierRepository seatTierRepository;

    @Autowired
    private SeatRepository seatRepository;

    @Autowired
    private EntityManager entityManager;

    private UUID sampleEventId;

    @BeforeEach
    void setUp() {
        Instant now = Instant.now();
        for (int e = 1; e <= 5; e++) {
            Event event = eventRepository.save(Event.builder()
                    .id(UUID.randomUUID())
                    .title("Test Concert " + e)
                    .slug("test-concert-" + e)
                    .description("Concert description " + e)
                    .category(EventCategory.CONCERT)
                    .status(EventStatus.PUBLISHED)
                    .venue("Arena " + e)
                    .city("Ho Chi Minh City")
                    .bannerUrl("https://example.com/banner-" + e + ".jpg")
                    .organizer("TicketBlitz")
                    .startTime(now.plus(e, ChronoUnit.DAYS))
                    .endTime(now.plus(e, ChronoUnit.DAYS).plus(3, ChronoUnit.HOURS))
                    .minPrice(BigDecimal.valueOf(500_000))
                    .totalSeats(10)
                    .availableSeats(10)
                    .build());

            if (e == 1) {
                sampleEventId = event.getId();
            }

            SeatTier vip = seatTierRepository.save(SeatTier.builder()
                    .id(UUID.randomUUID())
                    .event(event)
                    .name("VIP")
                    .price(BigDecimal.valueOf(1_500_000))
                    .colorHex("#F59E0B")
                    .sortOrder(1)
                    .build());

            SeatTier std = seatTierRepository.save(SeatTier.builder()
                    .id(UUID.randomUUID())
                    .event(event)
                    .name("Standard")
                    .price(BigDecimal.valueOf(500_000))
                    .colorHex("#3B82F6")
                    .sortOrder(2)
                    .build());

            List<Seat> seats = new ArrayList<>();
            for (int n = 1; n <= 4; n++) {
                seats.add(Seat.builder()
                        .id(UUID.randomUUID())
                        .event(event)
                        .seatTier(vip)
                        .seatCode("A" + n)
                        .rowLabel("A")
                        .seatNumber(n)
                        .status(SeatStatus.AVAILABLE)
                        .build());
            }
            for (int n = 1; n <= 6; n++) {
                seats.add(Seat.builder()
                        .id(UUID.randomUUID())
                        .event(event)
                        .seatTier(std)
                        .seatCode("B" + n)
                        .rowLabel("B")
                        .seatNumber(n)
                        .status(SeatStatus.AVAILABLE)
                        .build());
            }
            seatRepository.saveAll(seats);
        }
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Paginated event summaries uses JPQL Constructor Projection with constant SQL count (Zero N+1)")
    void findEventSummaries_zeroNPlusOne() {
        Statistics stats = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();
        stats.clear();

        Page<EventSummaryResponse> page = eventRepository.findEventSummaries(
                EventCategory.CONCERT, EventStatus.PUBLISHED, "%", PageRequest.of(0, 3));

        assertThat(page.getContent()).hasSize(3);
        assertThat(page.getTotalElements()).isEqualTo(5);
        // 1 SELECT for projection + 1 SELECT for count = at most 2 statements
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Seat map fetch uses @EntityGraph(seatTier) in a single SQL query (Zero N+1)")
    void findAllSeatsWithTier_singleQuery() {
        Statistics stats = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();
        stats.clear();

        List<Seat> seats = seatRepository.findAllByEventIdOrderByRowLabelAscSeatNumberAsc(sampleEventId);
        assertThat(seats).hasSize(10);

        // Accessing lazy seatTier on every seat must NOT trigger any additional SQL query
        for (Seat seat : seats) {
            assertThat(seat.getSeatTier().getName()).isNotBlank();
            assertThat(seat.getSeatTier().getPrice()).isPositive();
        }

        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Atomic conditional UPDATE marks seat SOLD once and rejects double-selling")
    void markSeatSoldAtomically_preventsDoubleSelling() {
        UUID buyer1 = UUID.randomUUID();
        UUID buyer2 = UUID.randomUUID();

        int firstUpdate = seatRepository.markSeatSoldAtomically(sampleEventId, "A1", buyer1, Instant.now());
        int secondUpdate = seatRepository.markSeatSoldAtomically(sampleEventId, "A1", buyer2, Instant.now());

        assertThat(firstUpdate).isEqualTo(1);
        assertThat(secondUpdate).isEqualTo(0);
    }
}
