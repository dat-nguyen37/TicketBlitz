package com.ticketblitz.ticket.redis;

import java.util.Optional;
import java.util.UUID;

/**
 * Centralizes the 3 Redis key layers (ARCHITECTURE_PATTERNS.md Section 2.1):
 * 1. Distributed Technical Lock (Redisson): lock:seat:{eventId}:{seatCode}
 * 2. Hold Session Key (TTL 360s):           hold:seat:{eventId}:{seatCode}
 * 3. Seat Map Read Cache (Redis Hash):      event:seats:{eventId}
 */
public final class RedisSeatKeyHelper {

    public static final long HOLD_TTL_SECONDS = 360L;
    public static final int UI_COUNTDOWN_SECONDS = 300;
    public static final long LOCK_WAIT_SECONDS = 5L;

    public static final String STATUS_AVAILABLE = "AVAILABLE";
    public static final String STATUS_SOLD = "SOLD";
    public static final String STATUS_BLOCKED = "BLOCKED";
    public static final String LOCKED_PREFIX = "LOCKED:";

    private static final String LOCK_KEY_PREFIX = "lock:seat:";
    private static final String HOLD_KEY_PREFIX = "hold:seat:";
    private static final String SEAT_MAP_KEY_PREFIX = "event:seats:";

    private RedisSeatKeyHelper() {
    }

    public static String lockKey(UUID eventId, String seatCode) {
        return LOCK_KEY_PREFIX + eventId + ":" + seatCode;
    }

    public static String holdKey(UUID eventId, String seatCode) {
        return HOLD_KEY_PREFIX + eventId + ":" + seatCode;
    }

    public static String seatMapKey(UUID eventId) {
        return SEAT_MAP_KEY_PREFIX + eventId;
    }

    public static String lockedValue(UUID userId) {
        return LOCKED_PREFIX + userId;
    }

    public static String holdValue(UUID userId, UUID orderId) {
        return orderId != null ? userId + ":" + orderId : userId.toString();
    }

    public static boolean isLockedValue(String value) {
        return value != null && value.startsWith(LOCKED_PREFIX);
    }

    public static String extractLockedUserId(String value) {
        if (!isLockedValue(value)) {
            return null;
        }
        return value.substring(LOCKED_PREFIX.length());
    }

    public static Optional<HoldKeyParts> parseHoldKey(String expiredKey) {
        if (expiredKey == null || !expiredKey.startsWith(HOLD_KEY_PREFIX)) {
            return Optional.empty();
        }
        String remainder = expiredKey.substring(HOLD_KEY_PREFIX.length());
        int separatorIdx = remainder.indexOf(':');
        if (separatorIdx <= 0 || separatorIdx == remainder.length() - 1) {
            return Optional.empty();
        }
        try {
            UUID eventId = UUID.fromString(remainder.substring(0, separatorIdx));
            String seatCode = remainder.substring(separatorIdx + 1);
            return Optional.of(new HoldKeyParts(eventId, seatCode));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public record HoldKeyParts(UUID eventId, String seatCode) {
    }
}
