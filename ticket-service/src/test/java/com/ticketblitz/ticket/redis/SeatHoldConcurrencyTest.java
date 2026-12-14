package com.ticketblitz.ticket.redis;

import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.ticket.kafka.TicketEventPublisher;
import com.ticketblitz.ticket.repository.SeatRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies Phase 6 requirement:
 * 20 concurrent threads attempting to hold the exact same seat -> strictly 1 succeeds, 19 fail with SEAT_ALREADY_LOCKED.
 */
class SeatHoldConcurrencyTest {

    @Test
    @DisplayName("20 concurrent users holding the same seat -> strictly 1 winner and 19 conflicts")
    void concurrentSeatHold_onlyOneThreadWins() throws Exception {
        UUID eventId = UUID.randomUUID();
        String seatCode = "A1";
        String mapKey = RedisSeatKeyHelper.seatMapKey(eventId);

        Map<String, String> redisHash = new ConcurrentHashMap<>();
        redisHash.put(seatCode, RedisSeatKeyHelper.STATUS_AVAILABLE);
        Map<String, String> redisStrings = new ConcurrentHashMap<>();
        ReentrantLock realLock = new ReentrantLock(true);

        RedissonClient redissonClient = mock(RedissonClient.class);
        RLock rLock = mock(RLock.class);
        when(redissonClient.getLock(anyString())).thenReturn(rLock);
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenAnswer(inv -> {
            long wait = inv.getArgument(0);
            TimeUnit unit = inv.getArgument(2);
            return realLock.tryLock(wait, unit);
        });
        when(rLock.isHeldByCurrentThread()).thenAnswer(inv -> realLock.isHeldByCurrentThread());
        doAnswer(inv -> {
            if (realLock.isHeldByCurrentThread()) {
                realLock.unlock();
            }
            return null;
        }).when(rLock).unlock();

        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        HashOperations<String, Object, Object> hashOps = mock(HashOperations.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);

        when(redisTemplate.hasKey(mapKey)).thenReturn(true);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(hashOps.get(mapKey, seatCode)).thenAnswer(inv -> redisHash.get(seatCode));
        doAnswer(inv -> {
            redisHash.put(inv.getArgument(1), inv.getArgument(2));
            return null;
        }).when(hashOps).put(anyString(), any(), any());
        doAnswer(inv -> {
            redisStrings.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(valueOps).set(anyString(), anyString(), any(Duration.class));

        SeatRepository seatRepository = mock(SeatRepository.class);
        TicketEventPublisher eventPublisher = mock(TicketEventPublisher.class);

        RedisSeatEngineImpl engine = new RedisSeatEngineImpl(
                redissonClient, redisTemplate, seatRepository, eventPublisher);

        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger lockConflicts = new AtomicInteger();
        List<Throwable> unexpectedErrors = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            UUID userId = UUID.randomUUID();
            pool.submit(() -> {
                ready.countDown();
                try {
                    startGate.await();
                    engine.holdSeats(eventId, List.of(seatCode), userId, null);
                    successes.incrementAndGet();
                } catch (BusinessException ex) {
                    if (ex.getErrorCode() == ErrorCode.SEAT_ALREADY_LOCKED) {
                        lockConflicts.incrementAndGet();
                    } else {
                        synchronized (unexpectedErrors) {
                            unexpectedErrors.add(ex);
                        }
                    }
                } catch (Throwable t) {
                    synchronized (unexpectedErrors) {
                        unexpectedErrors.add(t);
                    }
                } finally {
                    done.countDown();
                }
            });
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        startGate.countDown();
        assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();

        assertThat(unexpectedErrors).isEmpty();
        assertThat(successes.get()).isEqualTo(1);
        assertThat(lockConflicts.get()).isEqualTo(threads - 1);
        assertThat(redisHash.get(seatCode)).startsWith(RedisSeatKeyHelper.LOCKED_PREFIX);
        verify(eventPublisher, times(1)).publishSeatHeld(any());
    }
}
