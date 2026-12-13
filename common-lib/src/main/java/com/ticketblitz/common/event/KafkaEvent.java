package com.ticketblitz.common.event;

import com.ticketblitz.common.trace.TraceConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.MDC;

import java.time.Instant;
import java.util.UUID;

/**
 * Shared polyglot Kafka event envelope used across Java services and Node.js notification-service.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KafkaEvent<T> {

    private String eventId;
    private String eventType;
    private String traceId;
    private Instant timestamp;
    private T payload;

    public static <T> KafkaEvent<T> of(String eventType, T payload) {
        String currentTraceId = MDC.get(TraceConstants.MDC_TRACE_ID_KEY);
        return KafkaEvent.<T>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .traceId(currentTraceId != null ? currentTraceId : UUID.randomUUID().toString())
                .timestamp(Instant.now())
                .payload(payload)
                .build();
    }
}
