package com.ticketblitz.ticket.config;

import com.ticketblitz.ticket.domain.Event;
import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.domain.SeatStatus;
import com.ticketblitz.ticket.domain.SeatTier;
import com.ticketblitz.ticket.redis.RedisSeatEngine;
import com.ticketblitz.ticket.repository.EventRepository;
import com.ticketblitz.ticket.repository.SeatRepository;
import com.ticketblitz.ticket.repository.SeatTierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Seeds 12 events and 120 seats (10 per event: 4 VIP + 6 Standard) on an empty database,
 * then warms the Redis Hash seat maps (event:seats:{eventId}).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeedDataInitializer implements ApplicationRunner {

    private record Spec(String title, String slug, EventCategory category, EventStatus status,
                        String venue, String city, String organizer, int daysFromNow,
                        long vipPrice, long stdPrice, int soldCount) {
    }

    private static final List<Spec> SPECS = List.of(
            new Spec("Neon Horizon Live Tour", "neon-horizon-live-tour", EventCategory.CONCERT, EventStatus.PUBLISHED,
                    "My Dinh National Stadium", "Ha Noi", "Skyline Entertainment", 20, 2500000, 1200000, 3),
            new Spec("Sunset Echoes Music Festival", "sunset-echoes-music-festival", EventCategory.FESTIVAL, EventStatus.PUBLISHED,
                    "Phu Tho Indoor Arena", "Ho Chi Minh City", "Echo Productions", 35, 1800000, 900000, 2),
            new Spec("Future Dev Summit 2027", "future-dev-summit-2027", EventCategory.CONFERENCE, EventStatus.PUBLISHED,
                    "GEM Center", "Ho Chi Minh City", "DevConnect Vietnam", 45, 1500000, 700000, 1),
            new Spec("Galaxy Arena Esports Finals", "galaxy-arena-esports-finals", EventCategory.ESPORTS, EventStatus.PUBLISHED,
                    "Thanh Xuan Gymnasium", "Ha Noi", "Galaxy League", 28, 1200000, 500000, 4),
            new Spec("The Midnight Garden Play", "the-midnight-garden-play", EventCategory.THEATER, EventStatus.PUBLISHED,
                    "Municipal Theatre", "Da Nang", "Lotus Stage Group", 15, 900000, 450000, 2),
            new Spec("Laugh Out Loud Night", "laugh-out-loud-night", EventCategory.COMEDY, EventStatus.PUBLISHED,
                    "Saigon Opera House", "Ho Chi Minh City", "Giggle Club", 10, 800000, 400000, 3),
            new Spec("Acoustic Rain Sessions", "acoustic-rain-sessions", EventCategory.CONCERT, EventStatus.PUBLISHED,
                    "Hoa Binh Theatre", "Ho Chi Minh City", "Rainy Day Records", 12, 1400000, 700000, 5),
            new Spec("Electro Pulse Open Air", "electro-pulse-open-air", EventCategory.FESTIVAL, EventStatus.UPCOMING,
                    "Vinpearl Beach Park", "Nha Trang", "Pulse Collective", 90, 2200000, 1100000, 0),
            new Spec("AI & Cloud Expo", "ai-cloud-expo", EventCategory.CONFERENCE, EventStatus.UPCOMING,
                    "Sheraton Convention Hall", "Ha Noi", "TechBridge Asia", 75, 1700000, 800000, 0),
            new Spec("Champions Cup Qualifiers", "champions-cup-qualifiers", EventCategory.ESPORTS, EventStatus.PUBLISHED,
                    "Phu Dong Arena", "Can Tho", "Victory Series", 22, 1000000, 450000, 6),
            new Spec("Classic Strings Evening", "classic-strings-evening", EventCategory.THEATER, EventStatus.PUBLISHED,
                    "Hanoi Opera House", "Ha Noi", "Harmony Society", 18, 1600000, 800000, 2),
            new Spec("Stand-Up Showcase Finale", "stand-up-showcase-finale", EventCategory.COMEDY, EventStatus.PUBLISHED,
                    "Ben Thanh Hall", "Ho Chi Minh City", "Giggle Club", 8, 700000, 350000, 10)
    );

    private final EventRepository eventRepository;
    private final SeatTierRepository seatTierRepository;
    private final SeatRepository seatRepository;
    private final RedisSeatEngine redisSeatEngine;
    private final TransactionTemplate transactionTemplate;

    @Value("${ticketblitz.seed.enabled:true}")
    private boolean seedEnabled;

    @Value("${ticketblitz.redis.warm-on-startup:true}")
    private boolean warmOnStartup;

    @Override
    public void run(ApplicationArguments args) {
        if (seedEnabled && eventRepository.count() == 0) {
            transactionTemplate.executeWithoutResult(status -> seed());
            log.info("Seeded {} events with 120 seats", SPECS.size());
        }
        if (warmOnStartup) {
            for (UUID eventId : eventRepository.findAllEventIds()) {
                try {
                    redisSeatEngine.warmEventSeatMap(eventId);
                } catch (Exception ex) {
                    log.warn("Could not warm Redis seat map for event {}: {}", eventId, ex.getMessage());
                }
            }
        }
    }

    private void seed() {
        for (int i = 0; i < SPECS.size(); i++) {
            Spec s = SPECS.get(i);
            Instant start = Instant.now().plus(s.daysFromNow(), ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);

            Event event = eventRepository.save(Event.builder()
                    .id(UUID.randomUUID())
                    .title(s.title())
                    .slug(s.slug())
                    .description(s.title() + " - an unforgettable live experience hosted at " + s.venue() + ".")
                    .category(s.category())
                    .status(s.status())
                    .venue(s.venue())
                    .city(s.city())
                    .bannerUrl("https://picsum.photos/seed/" + s.slug() + "/1200/600")
                    .organizer(s.organizer())
                    .startTime(start)
                    .endTime(start.plus(3, ChronoUnit.HOURS))
                    .minPrice(BigDecimal.valueOf(s.stdPrice()).setScale(2))
                    .totalSeats(10)
                    .availableSeats(10 - s.soldCount())
                    .build());

            SeatTier vip = seatTierRepository.save(tier(event, "VIP", s.vipPrice(), "#F59E0B", 1));
            SeatTier std = seatTierRepository.save(tier(event, "Standard", s.stdPrice(), "#3B82F6", 2));

            List<Seat> seats = new ArrayList<>(10);
            int sold = s.soldCount();
            for (int n = 1; n <= 4; n++) {
                seats.add(seat(event, vip, "A", n, sold-- > 0));
            }
            for (int n = 1; n <= 6; n++) {
                seats.add(seat(event, std, "B", n, sold-- > 0));
            }
            seatRepository.saveAll(seats);
        }
    }

    private SeatTier tier(Event event, String name, long price, String color, int order) {
        return SeatTier.builder()
                .id(UUID.randomUUID())
                .event(event)
                .name(name)
                .price(BigDecimal.valueOf(price).setScale(2))
                .colorHex(color)
                .sortOrder(order)
                .build();
    }

    private Seat seat(Event event, SeatTier tier, String row, int number, boolean sold) {
        return Seat.builder()
                .id(UUID.randomUUID())
                .event(event)
                .seatTier(tier)
                .seatCode(row + number)
                .rowLabel(row)
                .seatNumber(number)
                .status(sold ? SeatStatus.SOLD : SeatStatus.AVAILABLE)
                .soldToUserId(sold ? UUID.nameUUIDFromBytes("seed-user".getBytes()) : null)
                .build();
    }
}
