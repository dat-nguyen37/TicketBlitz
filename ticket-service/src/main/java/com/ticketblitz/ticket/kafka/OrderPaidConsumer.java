package com.ticketblitz.ticket.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketblitz.common.event.KafkaEvent;
import com.ticketblitz.common.event.KafkaTopics;
import com.ticketblitz.common.event.OrderPaidPayload;
import com.ticketblitz.common.event.TicketFailedPayload;
import com.ticketblitz.common.event.TicketIssuedPayload;
import com.ticketblitz.common.trace.TraceConstants;
import com.ticketblitz.ticket.redis.RedisSeatEngine;
import com.ticketblitz.ticket.service.TicketIssuanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPaidConsumer {

    private final TicketIssuanceService ticketIssuanceService;
    private final RedisSeatEngine redisSeatEngine;
    private final TicketEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = KafkaTopics.ORDER_PAID, groupId = "${spring.kafka.consumer.group-id}")
    public void onOrderPaid(KafkaEvent<?> rawEvent) {
        if (rawEvent == null || rawEvent.getPayload() == null) {
            return;
        }

        String traceId = rawEvent.getTraceId();
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(TraceConstants.MDC_TRACE_ID_KEY, traceId);
        }

        try {
            OrderPaidPayload payload = objectMapper.convertValue(rawEvent.getPayload(), OrderPaidPayload.class);
            log.info("Consuming order.paid [eventId={}, orderCode={}, seats={}]",
                    rawEvent.getEventId(), payload.getOrderCode(), payload.getSeatCodes());

            try {
                TicketIssuedPayload issued = ticketIssuanceService.commitSeatsSold(
                        rawEvent.getEventId(),
                        rawEvent.getEventType(),
                        payload);

                if (issued == null) {
                    log.info("Skipping duplicate order.paid event [eventId={}]", rawEvent.getEventId());
                    return;
                }

                redisSeatEngine.markSeatsSoldInCache(payload.getEventId(), payload.getSeatCodes());
                eventPublisher.publishTicketIssued(issued);
                log.info("Successfully issued tickets for order [orderCode={}]", payload.getOrderCode());
            } catch (Exception ex) {
                log.error("Ticket issuance failed for order [orderCode={}]: {}",
                        payload.getOrderCode(), ex.getMessage());

                ticketIssuanceService.recordFailedEventProcessed(rawEvent.getEventId(), rawEvent.getEventType());
                eventPublisher.publishTicketFailed(TicketFailedPayload.builder()
                        .orderId(payload.getOrderId())
                        .orderCode(payload.getOrderCode())
                        .userId(payload.getUserId())
                        .eventId(payload.getEventId())
                        .seatCodes(payload.getSeatCodes())
                        .refundAmount(payload.getTotalAmount())
                        .reason(ex.getMessage())
                        .build());
            }
        } finally {
            MDC.remove(TraceConstants.MDC_TRACE_ID_KEY);
        }
    }
}
