package com.ticketblitz.ticket.service.impl;

import com.ticketblitz.common.dto.PageResponse;
import com.ticketblitz.common.dto.SpringPageMapper;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.ticket.domain.Event;
import com.ticketblitz.ticket.domain.EventCategory;
import com.ticketblitz.ticket.domain.EventStatus;
import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.domain.SeatStatus;
import com.ticketblitz.ticket.domain.SeatTier;
import com.ticketblitz.ticket.dto.CreateEventRequest;
import com.ticketblitz.ticket.dto.EventDetailResponse;
import com.ticketblitz.ticket.dto.EventSummaryResponse;
import com.ticketblitz.ticket.dto.SeatTierResponse;
import com.ticketblitz.ticket.dto.UpdateEventRequest;
import com.ticketblitz.ticket.dto.UpdateSeatTierPriceRequest;
import com.ticketblitz.ticket.redis.RedisSeatEngine;
import com.ticketblitz.ticket.repository.EventRepository;
import com.ticketblitz.ticket.repository.SeatRepository;
import com.ticketblitz.ticket.repository.SeatTierRepository;
import com.ticketblitz.ticket.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EventServiceImpl implements EventService {

    private static final int MAX_PAGE_SIZE = 100;

    private final EventRepository eventRepository;
    private final SeatTierRepository seatTierRepository;
    private final SeatRepository seatRepository;
    private final RedisSeatEngine redisSeatEngine;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EventSummaryResponse> getEvents(
            EventCategory category,
            EventStatus status,
            String search,
            int page,
            int size,
            String sort) {

        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, parseSort(sort));

        String searchPattern = StringUtils.hasText(search)
                ? "%" + search.trim().toLowerCase(Locale.ROOT) + "%"
                : "%";

        Page<EventSummaryResponse> result = eventRepository.findEventSummaries(
                category, status, searchPattern, pageable);

        return SpringPageMapper.toPageResponse(result);
    }

    @Override
    @Transactional(readOnly = true)
    public EventDetailResponse getEventDetail(UUID eventId) {
        Event event = eventRepository.findWithTiersById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));
        return toDetailResponse(event);
    }

    @Override
    @Transactional(readOnly = true)
    public EventDetailResponse getEventDetailBySlug(String slug) {
        Event event = eventRepository.findWithTiersBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Event", slug));
        return toDetailResponse(event);
    }

    @Override
    @Transactional
    public EventDetailResponse createEvent(CreateEventRequest request) {
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Event endTime must be after startTime");
        }

        BigDecimal minPrice = request.getTiers().stream()
                .map(CreateEventRequest.SeatTierCreateItem::getPrice)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        int totalSeats = request.getTiers().stream()
                .mapToInt(CreateEventRequest.SeatTierCreateItem::getSeatCount)
                .sum();

        String slug = generateUniqueSlug(request.getTitle());

        Event event = Event.builder()
                .id(UUID.randomUUID())
                .title(request.getTitle().trim())
                .slug(slug)
                .description(request.getDescription().trim())
                .category(request.getCategory())
                .status(request.getStatus())
                .venue(request.getVenue().trim())
                .city(request.getCity().trim())
                .bannerUrl(request.getBannerUrl().trim())
                .organizer(request.getOrganizer().trim())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .minPrice(minPrice)
                .totalSeats(totalSeats)
                .availableSeats(totalSeats)
                .build();

        event = eventRepository.save(event);

        List<SeatTier> savedTiers = new ArrayList<>();
        List<Seat> seatsToSave = new ArrayList<>(totalSeats);
        int sortOrder = 1;

        for (CreateEventRequest.SeatTierCreateItem tierReq : request.getTiers()) {
            SeatTier tier = SeatTier.builder()
                    .id(UUID.randomUUID())
                    .event(event)
                    .name(tierReq.getName().trim())
                    .price(tierReq.getPrice())
                    .colorHex(tierReq.getColorHex().trim())
                    .sortOrder(sortOrder++)
                    .build();
            tier = seatTierRepository.save(tier);
            savedTiers.add(tier);

            String rowLabel = tierReq.getRowLabel().trim().toUpperCase(Locale.ROOT);
            for (int num = 1; num <= tierReq.getSeatCount(); num++) {
                seatsToSave.add(Seat.builder()
                        .id(UUID.randomUUID())
                        .event(event)
                        .seatTier(tier)
                        .seatCode(rowLabel + num)
                        .rowLabel(rowLabel)
                        .seatNumber(num)
                        .status(SeatStatus.AVAILABLE)
                        .build());
            }
        }

        seatRepository.saveAll(seatsToSave);
        event.setSeatTiers(savedTiers);

        // Warm Redis seat map immediately for Memory-First reads
        redisSeatEngine.warmEventSeatMap(event.getId());

        return toDetailResponse(event);
    }

    @Override
    @Transactional
    public EventDetailResponse updateEvent(UUID eventId, UpdateEventRequest request) {
        Event event = eventRepository.findWithTiersById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));

        if (StringUtils.hasText(request.getTitle())) {
            event.setTitle(request.getTitle().trim());
        }
        if (StringUtils.hasText(request.getDescription())) {
            event.setDescription(request.getDescription().trim());
        }
        if (request.getCategory() != null) {
            event.setCategory(request.getCategory());
        }
        if (request.getStatus() != null) {
            event.setStatus(request.getStatus());
        }
        if (StringUtils.hasText(request.getVenue())) {
            event.setVenue(request.getVenue().trim());
        }
        if (StringUtils.hasText(request.getCity())) {
            event.setCity(request.getCity().trim());
        }
        if (StringUtils.hasText(request.getBannerUrl())) {
            event.setBannerUrl(request.getBannerUrl().trim());
        }
        if (StringUtils.hasText(request.getOrganizer())) {
            event.setOrganizer(request.getOrganizer().trim());
        }
        if (request.getStartTime() != null) {
            event.setStartTime(request.getStartTime());
        }
        if (request.getEndTime() != null) {
            event.setEndTime(request.getEndTime());
        }
        if (request.getMinPrice() != null) {
            event.setMinPrice(request.getMinPrice());
        }

        event = eventRepository.save(event);
        return toDetailResponse(event);
    }

    @Override
    @Transactional
    public SeatTierResponse updateSeatTierPrice(UUID eventId, UUID tierId, UpdateSeatTierPriceRequest request) {
        Event event = eventRepository.findWithTiersById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));

        SeatTier tier = event.getSeatTiers().stream()
                .filter(t -> t.getId().equals(tierId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("SeatTier", tierId));

        // Redis Hold Guard: refuse price modification if any seat in this tier is currently held
        List<String> tierSeatCodes = seatRepository.findAllBySeatTierId(tierId).stream()
                .map(Seat::getSeatCode)
                .toList();

        if (redisSeatEngine.hasAnyHeldSeat(eventId, tierSeatCodes)) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "Cannot modify seat tier price while seats in this tier are actively held by customers");
        }

        tier.setPrice(request.getPrice());
        seatTierRepository.save(tier);

        BigDecimal newMinPrice = event.getSeatTiers().stream()
                .map(SeatTier::getPrice)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        event.setMinPrice(newMinPrice);
        eventRepository.save(event);

        return SeatTierResponse.builder()
                .id(tier.getId())
                .name(tier.getName())
                .price(tier.getPrice())
                .colorHex(tier.getColorHex())
                .sortOrder(tier.getSortOrder())
                .build();
    }

    private EventDetailResponse toDetailResponse(Event event) {
        List<SeatTierResponse> tiers = event.getSeatTiers().stream()
                .map(t -> SeatTierResponse.builder()
                        .id(t.getId())
                        .name(t.getName())
                        .price(t.getPrice())
                        .colorHex(t.getColorHex())
                        .sortOrder(t.getSortOrder())
                        .build())
                .toList();

        return EventDetailResponse.builder()
                .id(event.getId())
                .title(event.getTitle())
                .slug(event.getSlug())
                .description(event.getDescription())
                .category(event.getCategory())
                .status(event.getStatus())
                .venue(event.getVenue())
                .city(event.getCity())
                .bannerUrl(event.getBannerUrl())
                .organizer(event.getOrganizer())
                .startTime(event.getStartTime())
                .endTime(event.getEndTime())
                .minPrice(event.getMinPrice())
                .totalSeats(event.getTotalSeats())
                .availableSeats(event.getAvailableSeats())
                .seatTiers(tiers)
                .build();
    }

    private Sort parseSort(String sort) {
        if (!StringUtils.hasText(sort)) {
            return Sort.by(Sort.Direction.ASC, "startTime");
        }
        String[] parts = sort.split(",");
        String property = parts[0].trim();
        List<String> allowed = List.of("startTime", "minPrice", "createdAt", "title", "availableSeats");
        if (!allowed.contains(property)) {
            property = "startTime";
        }
        Sort.Direction direction = parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, property);
    }

    private String generateUniqueSlug(String title) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        String baseSlug = normalized.isEmpty() ? "event" : normalized;
        String candidate = baseSlug;
        int counter = 1;
        while (eventRepository.existsBySlug(candidate)) {
            candidate = baseSlug + "-" + counter++;
        }
        return candidate;
    }
}
