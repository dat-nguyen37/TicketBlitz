package com.ticketblitz.ticket.redis;

import com.ticketblitz.common.event.SeatHeldPayload;
import com.ticketblitz.common.event.SeatReleasedPayload;
import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.ticket.domain.Seat;
import com.ticketblitz.ticket.kafka.TicketEventPublisher;
import com.ticketblitz.ticket.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisSeatEngineImpl implements RedisSeatEngine {

    private final RedissonClient redissonClient;
    private final StringRedisTemplate redisTemplate;
    private final SeatRepository seatRepository;
    private final TicketEventPublisher eventPublisher;

    @Override
    public Map<String, String> warmEventSeatMap(UUID eventId) {
        List<Seat> seats = seatRepository.findAllByEventIdOrderByRowLabelAscSeatNumberAsc(eventId);
        if (seats.isEmpty()) {
            return Collections.emptyMap();
        }

        String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);
        Map<String, String> entries = new HashMap<>(seats.size());

        for (Seat seat : seats) {
            String seatCode = seat.getSeatCode();
            String statusValue = seat.getStatus().name();

            // Preserve active hold session if Redis already has a valid hold key
            if (RedisSeatKeyHelper.STATUS_AVAILABLE.equals(statusValue)) {
                String holdValue = redisTemplate.opsForValue().get(RedisSeatKeyHelper.holdKey(eventId, seatCode));
                if (holdValue != null && !holdValue.isBlank()) {
                    String holderUserId = holdValue.contains(":")
                            ? holdValue.substring(0, holdValue.indexOf(':'))
                            : holdValue;
                    statusValue = RedisSeatKeyHelper.LOCKED_PREFIX + holderUserId;
                }
            }
            entries.put(seatCode, statusValue);
        }

        redisTemplate.opsForHash().putAll(mapKey, entries);
        log.debug("Warmed Redis seat map for event {} with {} seats", eventId, entries.size());
        return entries;
    }

    @Override
    public Map<String, String> getLiveSeatStatuses(UUID eventId) {
        String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);
        HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
        Map<String, String> cached = hashOps.entries(mapKey);
        if (cached == null || cached.isEmpty()) {
            return warmEventSeatMap(eventId);
        }
        return cached;
    }

    @Override
    public Instant holdSeats(UUID eventId, List<String> seatCodes, UUID userId, UUID orderId) {
        List<String> sortedCodes = seatCodes.stream()
                .map(String::trim)
                .distinct()
                .sorted()
                .toList();

        // Ensure seat map is present in Redis before acquiring seat locks
        String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);
        if (Boolean.FALSE.equals(redisTemplate.hasKey(mapKey))) {
            warmEventSeatMap(eventId);
        }

        List<RLock> acquiredLocks = new ArrayList<>(sortedCodes.size());
        Instant expiresAt = Instant.now().plusSeconds(RedisSeatKeyHelper.HOLD_TTL_SECONDS);

        try {
            // Acquire Redisson locks in deterministic sorted order to prevent deadlocks
            for (String seatCode : sortedCodes) {
                RLock lock = redissonClient.getLock(RedisSeatKeyHelper.lockKey(eventId, seatCode));
                boolean locked = lock.tryLock(RedisSeatKeyHelper.LOCK_WAIT_SECONDS, -1, TimeUnit.SECONDS);
                if (!locked) {
                    throw new BusinessException(
                            ErrorCode.SEAT_ALREADY_LOCKED,
                            "Seat " + seatCode + " is experiencing high demand. Please try again.");
                }
                acquiredLocks.add(lock);
            }

            HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
            String userLockedValue = RedisSeatKeyHelper.lockedValue(userId);

            // Validate every seat before mutating any state (all-or-nothing)
            for (String seatCode : sortedCodes) {
                String currentStatus = hashOps.get(mapKey, seatCode);
                if (currentStatus == null) {
                    throw new BusinessException(
                            ErrorCode.RESOURCE_NOT_FOUND,
                            "Seat " + seatCode + " does not exist for event " + eventId);
                }
                if (RedisSeatKeyHelper.STATUS_SOLD.equals(currentStatus)) {
                    throw new BusinessException(
                            ErrorCode.SEAT_ALREADY_SOLD,
                            "Seat " + seatCode + " has already been sold");
                }
                if (RedisSeatKeyHelper.STATUS_BLOCKED.equals(currentStatus)) {
                    throw new BusinessException(
                            ErrorCode.CONFLICT,
                            "Seat " + seatCode + " is currently unavailable");
                }
                if (RedisSeatKeyHelper.isLockedValue(currentStatus) && !userLockedValue.equals(currentStatus)) {
                    throw new BusinessException(
                            ErrorCode.SEAT_ALREADY_LOCKED,
                            "Seat " + seatCode + " is currently held by another user");
                }
            }

            // Apply hold TTL (360s) and update Redis Hash to LOCKED:{userId}
            String holdValue = RedisSeatKeyHelper.holdValue(userId, orderId);
            Duration ttl = Duration.ofSeconds(RedisSeatKeyHelper.HOLD_TTL_SECONDS);

            for (String seatCode : sortedCodes) {
                redisTemplate.opsForValue().set(RedisSeatKeyHelper.holdKey(eventId, seatCode), holdValue, ttl);
                hashOps.put(mapKey, seatCode, userLockedValue);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Interrupted while acquiring seat lock", ex);
        } finally {
            unlockAll(acquiredLocks);
        }

        // Publish Kafka seat.held events after releasing Redis technical locks
        for (String seatCode : sortedCodes) {
            eventPublisher.publishSeatHeld(SeatHeldPayload.builder()
                    .eventId(eventId)
                    .seatCode(seatCode)
                    .userId(userId)
                    .orderId(orderId)
                    .expiresAt(expiresAt)
                    .build());
        }

        return expiresAt;
    }

    @Override
    public void releaseSeats(UUID eventId, List<String> seatCodes, UUID userId, String reason) {
        List<String> sortedCodes = seatCodes.stream()
                .map(String::trim)
                .distinct()
                .sorted()
                .toList();

        String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);
        List<String> actuallyReleased = new ArrayList<>();

        for (String seatCode : sortedCodes) {
            RLock lock = redissonClient.getLock(RedisSeatKeyHelper.lockKey(eventId, seatCode));
            boolean locked = false;
            try {
                locked = lock.tryLock(RedisSeatKeyHelper.LOCK_WAIT_SECONDS, -1, TimeUnit.SECONDS);
                if (!locked) {
                    continue;
                }
                HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
                String currentStatus = hashOps.get(mapKey, seatCode);
                if (RedisSeatKeyHelper.isLockedValue(currentStatus)) {
                    String holder = RedisSeatKeyHelper.extractLockedUserId(currentStatus);
                    if (userId == null || userId.toString().equals(holder)) {
                        redisTemplate.delete(RedisSeatKeyHelper.holdKey(eventId, seatCode));
                        hashOps.put(mapKey, seatCode, RedisSeatKeyHelper.STATUS_AVAILABLE);
                        actuallyReleased.add(seatCode);
                    }
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                if (locked && lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        }

        for (String seatCode : actuallyReleased) {
            eventPublisher.publishSeatReleased(SeatReleasedPayload.builder()
                    .eventId(eventId)
                    .seatCode(seatCode)
                    .reason(reason)
                    .build());
        }
    }

    @Override
    public void markSeatsSoldInCache(UUID eventId, List<String> seatCodes) {
        String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);
        HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();

        for (String seatCode : seatCodes) {
            RLock lock = redissonClient.getLock(RedisSeatKeyHelper.lockKey(eventId, seatCode));
            boolean locked = false;
            try {
                locked = lock.tryLock(RedisSeatKeyHelper.LOCK_WAIT_SECONDS, -1, TimeUnit.SECONDS);
                hashOps.put(mapKey, seatCode, RedisSeatKeyHelper.STATUS_SOLD);
                redisTemplate.delete(RedisSeatKeyHelper.holdKey(eventId, seatCode));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                if (locked && lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        }
    }

    @Override
    public boolean isSeatCurrentlyHeld(UUID eventId, String seatCode) {
        if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisSeatKeyHelper.holdKey(eventId, seatCode)))) {
            return true;
        }
        Object status = redisTemplate.opsForHash().get(RedisSeatKeyHelper.seatMapKey(eventId), seatCode);
        return status != null && RedisSeatKeyHelper.isLockedValue(status.toString());
    }

    @Override
    public boolean hasAnyHeldSeat(UUID eventId, List<String> seatCodes) {
        for (String seatCode : seatCodes) {
            if (isSeatCurrentlyHeld(eventId, seatCode)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getHoldRemainingUiSeconds(UUID eventId, String seatCode) {
        Long ttlSeconds = redisTemplate.getExpire(RedisSeatKeyHelper.holdKey(eventId, seatCode), TimeUnit.SECONDS);
        if (ttlSeconds == null || ttlSeconds <= 0) {
            return 0;
        }
        long graceBuffer = RedisSeatKeyHelper.HOLD_TTL_SECONDS - RedisSeatKeyHelper.UI_COUNTDOWN_SECONDS;
        long uiRemaining = ttlSeconds - graceBuffer;
        return (int) Math.max(0, Math.min(RedisSeatKeyHelper.UI_COUNTDOWN_SECONDS, uiRemaining));
    }

    @Override
    public void handleHoldExpired(UUID eventId, String seatCode) {
        RLock lock = redissonClient.getLock(RedisSeatKeyHelper.lockKey(eventId, seatCode));
        boolean locked = false;
        boolean released = false;

        try {
            locked = lock.tryLock(RedisSeatKeyHelper.LOCK_WAIT_SECONDS, -1, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("Could not acquire lock on expired seat {}:{}", eventId, seatCode);
                return;
            }

            // Double-check key is still expired (user didn't re-hold right before lock acquisition)
            if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisSeatKeyHelper.holdKey(eventId, seatCode)))) {
                return;
            }

            String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);
            HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
            String currentStatus = hashOps.get(mapKey, seatCode);

            if (RedisSeatKeyHelper.isLockedValue(currentStatus)) {
                hashOps.put(mapKey, seatCode, RedisSeatKeyHelper.STATUS_AVAILABLE);
                released = true;
                log.info("Auto-released expired seat hold [eventId={}, seatCode={}]", eventId, seatCode);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }

        if (released) {
            eventPublisher.publishSeatReleased(SeatReleasedPayload.builder()
                    .eventId(eventId)
                    .seatCode(seatCode)
                    .reason("HOLD_EXPIRED")
                    .build());
        }
    }

    private void unlockAll(List<RLock> locks) {
        for (int i = locks.size() - 1; i >= 0; i--) {
            RLock lock = locks.get(i);
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
