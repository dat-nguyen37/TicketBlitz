package com.ticketblitz.ticket.kafka;

import com.ticketblitz.common.event.KafkaEvent;
import com.ticketblitz.common.event.KafkaTopics;
import com.ticketblitz.common.event.SeatHeldPayload;
import com.ticketblitz.common.event.SeatReleasedPayload;
import com.ticketblitz.common.event.TicketFailedPayload;
import com.ticketblitz.common.event.TicketIssuedPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishSeatHeld(SeatHeldPayload payload) {
        KafkaEvent<SeatHeldPayload> event = KafkaEvent.of(KafkaTopics.SEAT_HELD, payload);
        send(KafkaTopics.SEAT_HELD, payload.getEventId().toString(), event);
    }

    public void publishSeatReleased(SeatReleasedPayload payload) {
        KafkaEvent<SeatReleasedPayload> event = KafkaEvent.of(KafkaTopics.SEAT_RELEASED, payload);
        send(KafkaTopics.SEAT_RELEASED, payload.getEventId().toString(), event);
    }

    public void publishTicketIssued(TicketIssuedPayload payload) {
        KafkaEvent<TicketIssuedPayload> event = KafkaEvent.of(KafkaTopics.TICKET_ISSUED, payload);
        send(KafkaTopics.TICKET_ISSUED, payload.getOrderId().toString(), event);
    }

    public void publishTicketFailed(TicketFailedPayload payload) {
        KafkaEvent<TicketFailedPayload> event = KafkaEvent.of(KafkaTopics.TICKET_FAILED, payload);
        send(KafkaTopics.TICKET_FAILED, payload.getOrderId().toString(), event);
    }

    private void send(String topic, String key, KafkaEvent<?> event) {
        kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish Kafka event [topic={}, eventId={}]: {}",
                        topic, event.getEventId(), ex.getMessage(), ex);
            } else {
                log.info("Published Kafka event [topic={}, key={}, eventId={}]",
                        topic, key, event.getEventId());
            }
        });
    }
}
