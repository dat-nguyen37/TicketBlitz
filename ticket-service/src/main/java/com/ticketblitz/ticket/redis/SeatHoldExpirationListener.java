package com.ticketblitz.ticket.redis;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Listens to Redis Keyspace Expiration events (__keyevent@*__:expired)
 * to automatically release expired seat holds (hold:seat:{eventId}:{seatCode}).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeatHoldExpirationListener implements MessageListener {

    private final RedisSeatEngine redisSeatEngine;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = new String(message.getBody(), StandardCharsets.UTF_8);
        RedisSeatKeyHelper.parseHoldKey(expiredKey).ifPresent(parts -> {
            log.debug("Received Redis expiration event for hold key: {}", expiredKey);
            redisSeatEngine.handleHoldExpired(parts.eventId(), parts.seatCode());
        });
    }
}
