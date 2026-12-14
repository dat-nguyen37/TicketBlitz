package com.ticketblitz.orderpayment.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketblitz.common.event.KafkaEvent;
import com.ticketblitz.common.event.KafkaTopics;
import com.ticketblitz.common.event.TicketFailedPayload;
import com.ticketblitz.common.event.TicketIssuedPayload;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.orderpayment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketSagaConsumer {

    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = KafkaTopics.TICKET_FAILED, groupId = "${spring.kafka.consumer.group-id}")
    public void onTicketFailed(KafkaEvent<?> rawEvent) {
        if (rawEvent == null || rawEvent.getPayload() == null) {
            return;
        }
        withTrace(rawEvent.getTraceId(), () -> {
            TicketFailedPayload payload = objectMapper.convertValue(rawEvent.getPayload(), TicketFailedPayload.class);
            log.warn("Consuming ticket.failed [eventId={}, orderCode={}, reason={}]",
                    rawEvent.getEventId(), payload.getOrderCode(), payload.getReason());
            paymentService.handleTicketFailed(rawEvent.getEventId(), rawEvent.getEventType(), payload);
        });
    }

    @KafkaListener(topics = KafkaTopics.TICKET_ISSUED, groupId = "${spring.kafka.consumer.group-id}")
    public void onTicketIssued(KafkaEvent<?> rawEvent) {
        if (rawEvent == null || rawEvent.getPayload() == null) {
            return;
        }
        withTrace(rawEvent.getTraceId(), () -> {
            TicketIssuedPayload payload = objectMapper.convertValue(rawEvent.getPayload(), TicketIssuedPayload.class);
            log.info("Consuming ticket.issued [eventId={}, orderCode={}]",
                    rawEvent.getEventId(), payload.getOrderCode());
            paymentService.handleTicketIssued(rawEvent.getEventId(), rawEvent.getEventType(), payload);
        });
    }

    private void withTrace(String traceId, Runnable action) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(TraceConstants.MDC_TRACE_ID_KEY, traceId);
        }
        try {
            action.run();
        } finally {
            MDC.remove(TraceConstants.MDC_TRACE_ID_KEY);
        }
    }
}
